package app.manguang.reader;

import org.json.*;
import static java.nio.charset.StandardCharsets.UTF_8;

class DetailCheck {
    public static void main(String[] args) throws Exception {
        boolean failed = false;
        for (int type = 0; type < 3; type++) {
            try {
                JSONArray list = new JSONObject(new String(Video.list(type, 1, ""), UTF_8)).getJSONArray("items");
                String key = list.getJSONObject(0).getString("key");
                if (!VideoSite.trusted(Video.resolve(key))) throw new AssertionError("Invalid detail link");
                JSONObject detail = Video.detail(key);
                JSONArray related = detail.getJSONArray("related");
                boolean hasTitle = !detail.getString("title").trim().isEmpty();
                boolean player = detail.getBoolean("hasPlayer");
                System.out.println("type=" + type + " title=" + hasTitle + " player=" + player + " related=" + related.length());
                JSONObject streams = detail.getJSONObject("sources");
                System.out.println("mp4="+streams.has("mp4")+" hls="+streams.has("hls"));
                if (!hasTitle || !player || streams.length()==0) failed = true;
                for (int i = 0; i < related.length(); i++) {
                    if (!VideoSite.trusted(Video.resolve(related.getJSONObject(i).getString("key")))) failed = true;
                }
            } catch (Exception e) {
                System.out.println("type=" + type + " failure=" + (e instanceof Video.Failed ? ((Video.Failed)e).codes : Video.diagnosis(e)));
                failed = true;
            }
        }
        if (failed) throw new AssertionError("Detail check incomplete");
    }
}
