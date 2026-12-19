package app.manguang.reader;

import org.json.JSONArray;
import org.json.JSONObject;
import java.net.URI;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

final class VideoDetail {
    private static final Pattern HLS = Pattern.compile(
        "\\bhls\\.loadSource\\(\\s*['\"](https://[^'\"\\s]+)['\"]\\s*\\)");

    private static void addSource(JSONObject sources, String address) throws Exception {
        URI uri;
        try { uri = new URI(address); } catch (java.net.URISyntaxException e) { return; }
        String host = uri.getHost();
        if (!"https".equals(uri.getScheme()) || host == null || uri.getRawUserInfo() != null ||
                uri.getPort() != -1 || uri.getFragment() != null) return;
        if (!host.matches("ms18comic(-[0-9]+)?[.]iiooxx[.]rocks|cosr-wac[.]cc|(cdn-)?freemsall[.]vipair8[.]cc")) return;
        String path = uri.getPath();
        String format = path.endsWith(".mp4") ? "mp4" : path.endsWith(".m3u8") ? "hls" : null;
        if (format != null && !sources.has(format)) sources.put(format, address);
    }

    static JSONObject sources(Document doc) throws Exception {
        JSONObject sources = new JSONObject();
        Element player = doc.selectFirst("video#vplayer");
        if (player == null || doc.selectFirst("#challenge-form, #challenge-running, #cf-challenge-running, .modal.show, .modal.in[aria-hidden=false]:not(#bouns-popup), .modal.in[style~=display\\s*:\\s*block]") != null)
            return sources;
        if (player.hasAttr("src")) addSource(sources, player.absUrl("src"));
        for (Element source : player.select("source[src]")) addSource(sources, source.absUrl("src"));
        // COS pages configure the player inline. Read literal URLs only, never run page scripts.
        for (Element script : doc.select("script:not([src])")) {
            String code = script.data();
            if (!code.contains("vplayer")) continue;
            Matcher match = HLS.matcher(code);
            if (match.find()) addSource(sources, match.group(1));
        }
        return sources;
    }

    static JSONObject parse(Document doc, int type, String origin) throws Exception {
        Element heading = doc.selectFirst("h1.title-truncate-index, .player_m h1, h1[itemprop=name]");
        String title = heading == null ? "" : heading.text().trim();
        if (title.isEmpty()) title = doc.select("meta[property=og:title]").attr("content").trim();
        if (title.isEmpty()) title = doc.select("h1").first() == null ? "" : doc.selectFirst("h1").text();

        Document scope = Document.createShell(origin);
        for (Element section : doc.select("#related_videos, #related_movies, #related-videos, #related-movies, .related-videos, .related-movies, .related_videos, .related_movies")) {
            scope.body().appendChild(section.clone());
        }
        JSONArray related = Video.parse(scope, type, 1, origin).getJSONArray("items");
        return new JSONObject().put("title", title)
                .put("sources", sources(doc))
                .put("hasPlayer", doc.selectFirst("video") != null)
                .put("related", related);
    }
}
