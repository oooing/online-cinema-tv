package com.oooing.cinematv;

import org.junit.Test;
import static org.junit.Assert.*;

public class PosterSourceTest {
    @Test public void readsCurrentWebsiteConfigurationWithoutExecutingScripts() {
        String script = "const _BT={imghost:'https://img.1234cdn.com',imgc:{x:128,xx:256}};throw new Error();";
        assertEquals("https://img.1234cdn.com/img/", PosterSource.imageBase(script));
        assertEquals("https://images.example.com/img/",
                PosterSource.imageBase("const _BT = { imghost: \"https://images.example.com/\" };"));
    }

    @Test public void missingOrInvalidHostsDoNotReplaceTheWorkingConfiguration() {
        String[] hosts = {"http://example.com", "https://user:password@example.com",
                "https://example.com/path", "https://example.com/?key=value", "https://example.com:8443"};
        for (String host : hosts) {
            assertEquals("", PosterSource.imageBase("const _BT={imghost:'" + host + "'};"));
        }
        assertEquals("", PosterSource.imageBase("const other={imghost:'https://example.com'};"));
    }

    @Test public void readsOnlyTheSitesOwnGlobalsScript() {
        String html = "<script src='https://external.example/static/cache/js/globals-a.js'></script>"
                + "<script src='/static/cache/js/run-b.js'></script>"
                + "<script src='/static/cache/js/globals-13d97db6.js'></script>";
        assertEquals("https://site.example/static/cache/js/globals-13d97db6.js",
                PosterSource.configUrl(html, "https://site.example"));
        assertEquals("", PosterSource.configUrl(
                "<script src='http://site.example/static/cache/js/globals-a.js'></script>", "https://site.example"));
    }

    @Test public void changedHostReachesCatalogSearchAndDetails() throws Exception {
        String base = "https://images.example.com/img/";
        Models.Catalog catalog = SiteParser.catalog("_obj.inlist={\"i\":[\"a\"],\"t\":[\"影片\"]};", "mv", base);
        assertEquals(base + "mv/a/256.webp", catalog.films.get(0).poster);
        Models.Catalog search = SiteParser.catalog(
                "_obj.search={\"l\":{\"i\":[\"b\"],\"title\":[\"剧集\"],\"d\":[\"tv\"]}};", "mv", base);
        assertEquals(base + "tv/b/256.webp", search.films.get(0).poster);
        Models.Detail detail = SiteParser.detail("_obj.d={\"title\":\"影片\"};", catalog.films.get(0), base);
        assertEquals(base + "mv/a/384.webp", detail.film.poster);
    }
}
