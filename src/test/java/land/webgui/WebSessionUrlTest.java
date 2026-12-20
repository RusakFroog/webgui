package land.webgui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

class WebSessionUrlTest {

    @Test
    void theSameFileWhateverTheTokenAndRoute() {
        assertEquals("webgui://index.html", WebSession.filePart("webgui://index.html?webgui_token=a.b#/shop"));
        assertEquals("webgui://index.html", WebSession.filePart("webgui://index.html#/shop?tab=1"));
        assertEquals("webgui://index.html", WebSession.filePart("WebGUI:///index.html"));
        assertEquals("webgui://index.html", WebSession.filePart("webgui://"));
        assertEquals("https://a.example/app", WebSession.filePart(" https://a.example/app?x=1 "));
        assertEquals("", WebSession.filePart(null));
        assertNotEquals(WebSession.filePart("webgui://index.html"), WebSession.filePart("webgui://shop.html#/shop"));
    }

    @Test
    void theRouteIsTheWholeFragment() {
        assertEquals("#/shop?tab=1", WebSession.route("webgui://index.html?webgui_token=a#/shop?tab=1"));
        assertEquals("", WebSession.route("webgui://index.html"));
        assertEquals("", WebSession.route("webgui://index.html#"));
        assertEquals("", WebSession.route(null));
    }
}
