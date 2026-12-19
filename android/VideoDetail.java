package app.manguang.reader;

import org.json.JSONArray;
import org.json.JSONObject;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

final class VideoDetail {
    static JSONObject parse(Document doc, int type, String origin) throws Exception {
        Element heading = doc.selectFirst("h1.title-truncate-index, .player_m h1, h1[itemprop=name]");
        String title = heading == null ? "" : heading.text().trim();
        if (title.isEmpty()) title = doc.select("meta[property=og:title]").attr("content").trim();
        if (title.isEmpty()) title = doc.select("h1").first() == null ? "" : doc.selectFirst("h1").text();

        JSONArray related = new JSONArray();
        Document scope = Document.createShell(origin);
        for (Element section : doc.select("#related_videos, #related_movies, #related-videos, #related-movies, .related-videos, .related-movies, .related_videos, .related_movies")) {
            scope.body().appendChild(section.clone());
        }
        JSONArray candidates = Video.parse(scope, type, 1, origin).getJSONArray("items");
        for (int i = 0; i < candidates.length() && related.length() < 6; i++) {
            related.put(candidates.getJSONObject(i));
        }
        return new JSONObject().put("title", title)
                .put("hasPlayer", doc.selectFirst("video") != null)
                .put("related", related);
    }
}
