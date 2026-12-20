package land.webgui.paper;

/**
 * Thrown by an RPC handler, or a future it returns completed with it, to fail the call with a code
 * of its own: the page's {@code callServerRpc} rejects with an {@code Error} whose {@code code} is
 * {@link #code()}. Anything else a handler throws reaches the page as {@code internal_error}.
 */
public class RpcException extends RuntimeException {

    private final String code;

    /** @param code short and machine-readable, {@code not_enough_money} say: a page switches on it */
    public RpcException(String code) {
        super(code);
        this.code = code;
    }

    public RpcException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
