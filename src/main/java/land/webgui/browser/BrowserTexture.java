package land.webgui.browser;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.concurrent.atomic.AtomicInteger;
import space.webgui.wmc.api.Damage;
import space.webgui.wmc.api.Frame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import com.mojang.blaze3d.systems.RenderSystem;

/**
 * A browser frame as something Minecraft can draw.
 *
 * <p>The texture is a {@code GpuTexture} written through a command encoder, which takes RGBA
 * while Chromium paints BGRA, so the exchange is ours to do.
 *
 * <p>Three things in it earn their keep, and all three are about not paying for pixels twice.
 *
 * <p><strong>Nothing is uploaded twice.</strong> A page that is not animating paints rarely,
 * and sending a megabyte to the card every frame regardless is the easiest way to make an
 * embedded browser look expensive. The frame carries a revision; this keeps the last one it
 * sent and does nothing while it has not moved.
 *
 * <p><strong>Nor is more of it uploaded than changed.</strong> A caret blinking in a text box
 * is a few hundred pixels while the page around it is a megabyte. The frame is asked what has
 * moved since the revision last sent — which is not always the one before it, because a page
 * may paint several times between two frames of the game — and only that rectangle is
 * fetched, converted and sent.
 *
 * <p><strong>There is no second copy of the picture.</strong> Minecraft's own dynamic texture
 * keeps the whole image in memory beside the one on the GPU, which for a browser means
 * several megabytes holding pixels that are already on the card.
 */
public final class BrowserTexture extends AbstractTexture {

    private static final AtomicInteger COUNTER = new AtomicInteger();

    /** What a dynamic texture asks for: one that can be drawn and written into. */
    private static final int USAGE = 5;

    private final Identifier id;

    private final String label;

    private ByteBuffer scratch;
    private int width;
    private int height;
    private long uploaded = -1;
    /** Pixels sent to the GPU so far, all told: what this texture has cost, for a budget. */
    private long uploadedPixels;

    public BrowserTexture() {
        int serial = COUNTER.incrementAndGet();
        this.label = "webgui/browser/" + serial;
        this.id = Identifier.fromNamespaceAndPath("webgui", "browser/" + serial);
    }

    /**
     * Puts what has changed on the GPU, and answers where the picture is.
     *
     * <p>Must be called on the render thread, like everything else that touches a texture.
     *
     * @return the texture, or {@code null} if the page has painted nothing yet
     */
    public Identifier upload(Frame frame) {
        if (frame == null || frame.isEmpty()) {
            return null;
        }
        if (width != frame.width() || height != frame.height()) {
            resize(frame.width(), frame.height());
        }
        long revision = frame.revision();
        if (revision == uploaded) {
            return id;
        }
        Damage damage = frame.damageSince(uploaded);
        if (damage.isEmpty()) {
            // Painted, and none of it visible. The revision still moves, so that the next
            // call asks about the right span rather than about this paint again.
            uploaded = revision;
            return id;
        }

        int needed = damage.width() * damage.height() * 4;
        if (scratch == null || scratch.capacity() < needed) {
            scratch = ByteBuffer.allocateDirect(needed).order(ByteOrder.nativeOrder());
        }
        scratch.clear().limit(needed);
        frame.copyTo(scratch, damage);
        scratch.flip();

        // The command encoder takes RGBA and Chromium paints BGRA, so the exchange is ours.
        swapChannels(scratch, damage.width() * damage.height());
        RenderSystem.getDevice().createCommandEncoder().writeToTexture(
                this.texture, scratch, com.mojang.blaze3d.platform.NativeImage.Format.RGBA, 0, 0,
                damage.x(), damage.y(), damage.width(), damage.height());

        uploaded = revision;
        uploadedPixels += (long) damage.width() * damage.height();
        return id;
    }

    /** Pixels sent to the GPU since this texture was made; only ever grows. */
    public long uploadedPixels() {
        return uploadedPixels;
    }

    /** Whether there is a picture to draw. */
    public boolean isReady() {
        return uploaded >= 0;
    }

    /** The texture identifier, valid only after a successful {@link #upload}. */
    public Identifier id() {
        return id;
    }

    private void resize(int newWidth, int newHeight) {
        releaseGpu();
        width = newWidth;
        height = newHeight;
        scratch = null;
        uploaded = -1;

        var device = RenderSystem.getDevice();
        this.texture = device.createTexture(label, USAGE,
                com.mojang.blaze3d.textures.TextureFormat.RGBA8, width, height, 1, 1);
        this.textureView = device.createTextureView(this.texture);
        Minecraft.getInstance().getTextureManager().register(id, this);
    }

    /**
     * BGRA to RGBA in place, one pixel per iteration.
     *
     * <p>Read little-endian, a BGRA pixel is {@code 0xAARRGGBB} and an RGBA one is
     * {@code 0xAABBGGRR}: the same bits with red and blue exchanged. Alpha and green stay
     * where they are, which is why this is three operations rather than four byte moves.
     */
    private static void swapChannels(ByteBuffer pixels, int count) {
        IntBuffer view = pixels.duplicate().order(ByteOrder.nativeOrder()).asIntBuffer();
        int total = Math.min(count, view.remaining());
        for (int i = 0; i < total; i++) {
            int bgra = view.get(i);
            view.put(i, (bgra & 0xFF00FF00) | ((bgra >>> 16) & 0x000000FF) | ((bgra & 0x000000FF) << 16));
        }
    }

    /**
     * Takes the texture out of the game's register, which also closes it.
     *
     * <p>Only from outside — never from {@link #close()}. The game closes its texture manager
     * by walking its own map and closing each texture in turn, so a {@code close} that reached
     * back and removed an entry modified that map mid-walk: the game died on
     * {@code ConcurrentModificationException} every time it was shut down with a page open.
     */
    void unregister() {
        if (this.texture == null && width == 0) {
            return;
        }
        Minecraft.getInstance().getTextureManager().release(id);
    }

    @Override
    public void close() {
        releaseGpu();
        scratch = null;
        uploaded = -1;
        width = 0;
        height = 0;
    }

    /** Frees what is on the card, and touches nothing the game is iterating. */
    private void releaseGpu() {
        super.close();
    }
}
