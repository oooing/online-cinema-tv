package com.oooing.cinematv;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import okhttp3.HttpUrl;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;

/** Read the site's public image configuration without executing its JavaScript. */
final class PosterSource {
    static final String DEFAULT_BASE = "https://img.1234cdn.com/img/";
    private static final Pattern IMAGE_HOST = Pattern.compile(
            "\\b_BT\\s*=\\s*\\{[^{}]*?\\bimghost\\s*:\\s*(['\"])(https://[^'\"\\s]+)\\1");

    static String configUrl(String html, String siteBase) {
        HttpUrl origin = HttpUrl.get(siteBase);
        for (Element script : Jsoup.parse(html).select("script[src]")) {
            HttpUrl url = origin.resolve(script.attr("src"));
            if (url != null && url.scheme().equals(origin.scheme())
                    && url.host().equals(origin.host()) && url.port() == origin.port()
                    && url.username().isEmpty() && url.password().isEmpty()
                    && url.encodedPath().matches("/static/(?:cache/)?js/globals(?:-[A-Za-z0-9]+)?\\.js")) {
                return url.toString();
            }
        }
        return "";
    }

    static String imageBase(String javascript) {
        Matcher match = IMAGE_HOST.matcher(javascript);
        if (!match.find()) return "";
        HttpUrl url = HttpUrl.parse(match.group(2));
        if (url == null || !url.isHttps() || url.port() != 443
                || !url.username().isEmpty() || !url.password().isEmpty()
                || !url.encodedPath().equals("/") || url.query() != null || url.fragment() != null) {
            return "";
        }
        return url.resolve("/img/").toString();
    }
}
