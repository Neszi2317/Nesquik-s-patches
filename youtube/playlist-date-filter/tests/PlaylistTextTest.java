package fr.nesquik.playlistdate;
import org.json.JSONObject;
public final class PlaylistTextTest {
    private static void expect(String expected, JSONObject value) {
        String actual = PlaylistText.parse(value);
        if (!expected.equals(actual)) throw new AssertionError(actual);
    }
    public static void main(String[] args) {
        expect("", null);
        expect("", new JSONObject("{}"));
        expect("Title", new JSONObject("{\"simpleText\":\"Title\"}"));
        expect("Title", new JSONObject("{\"runs\":[{\"text\":\"Ti\"},{\"text\":\"tle\"}]}"));
        expect("John Doe", new JSONObject("{\"runs\":[null,{\"text\":\"John \"},{},{\"text\":\"Doe\"}]}"));
        expect("1:20", new JSONObject("{\"simpleText\":\"1:20\",\"runs\":[{\"text\":\"ignored\"}]}"));
        System.out.println("6 playlist text assertions");
    }
}
