package land.webgui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

class WebPlayerModelTest {

    private static WebPlayerModel.Area parse(String json) {
        return WebPlayerModel.parse(JsonParser.parseString(json).getAsJsonObject());
    }

    @Test
    void readsARectangle() {
        assertEquals(new WebPlayerModel.Area(0.25, 0.5, 0.25, 0.375),
                parse("{\"x\":0.25,\"y\":0.5,\"width\":0.25,\"height\":0.375}"));
    }

    @Test
    void keepsOnlyThePartOnThePage() {
        assertEquals(new WebPlayerModel.Area(0, 0.5, 0.25, 0.5),
                parse("{\"x\":-0.25,\"y\":0.5,\"width\":0.5,\"height\":1e9}"));
    }

    @Test
    void anythingElseHidesTheModel() {
        assertNull(parse("{}"));
        assertNull(parse("{\"x\":0,\"y\":0,\"width\":0,\"height\":1}"));
        assertNull(parse("{\"x\":2,\"y\":0,\"width\":1,\"height\":1}"));
        assertNull(parse("{\"x\":\"a\",\"y\":null,\"width\":[],\"height\":1}"));
    }
}
