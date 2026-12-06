package com.oooing.cinematv;
import org.json.*;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class SiteParserTest {
    @Test public void extractsJsonWithoutRunningScripts() throws Exception {
        String source="<script>_obj.header={\"n\":1}; _obj.d={\"summary\":\"escaped \\\" quote; } text\",\"title\":\"电影\"};throw new Error();</script>";
        JSONObject d=(JSONObject)SiteParser.assignment(source,"d");assertEquals("电影",d.getString("title"));assertEquals("escaped \" quote; } text",d.getString("summary"));
    }
    @Test public void expandsCompressedAndSpecialEpisodes() throws Exception {
        JSONArray a=new JSONArray("[\"预告\",[[\"第\",\"集\"],[1,3]],[[\"第\",\"集\"],5],\"特别篇\"]");
        assertEquals(Arrays.asList("预告","第1集","第2集","第3集","第5集","特别篇"),Models.expandEpisodes(a));
    }
    @Test public void parsesMixedSearchCategoriesAndDeduplicates() throws Exception {
        Models.Catalog c=SiteParser.catalog("_obj.inlist={\"i\":[\"a\",\"b\",\"a\"],\"t\":[\"电影\",\"剧集\",\"电影\"],\"ty\":[1,2,1],\"a\":[[2026],[2025],[2026]],\"d\":[8.2,9,8.2]};","mv");
        assertEquals(2,c.films.size());assertEquals("tv/b",c.films.get(1).key());assertEquals("8.2",c.films.get(0).score);
        assertEquals("https://img.1234cdn.com/img/mv/a/256.webp",c.films.get(0).poster);
    }
    @Test public void missingOnlineLinesIsValidEmptyDetail() throws Exception {
        Models.Film f=new Models.Film();f.id="abc";Models.Detail detail=SiteParser.detail("_obj.d={\"title\":\"片名\",\"summary\":\"<p>简介</p>\",\"fa\":2};",f);
        assertEquals("简介",detail.film.summary);assertTrue(detail.favorite);assertTrue(Models.lines(null).isEmpty());
    }
    @Test public void parsesSearchNestedListAndEmptyResults() throws Exception {
        Models.Catalog c=SiteParser.catalog("_obj.search={\"q\":\"沙丘\",\"l\":{\"i\":[\"a\",\"b\"],\"title\":[\"<em>沙丘</em>\",\"沙丘：预言\"],\"d\":[\"mv\",\"tv\"],\"year\":[2021,2024],\"pf\":{\"db\":{\"s\":[7.7,8.2]}}}};","mv");
        assertEquals(2,c.films.size());assertEquals("沙丘",c.films.get(0).title);assertEquals("tv/b",c.films.get(1).key());assertEquals("7.7",c.films.get(0).score);assertEquals("2024",c.films.get(1).subtitle);
        assertTrue(SiteParser.catalog("_obj.search={\"l\":[]};","mv").films.isEmpty());
    }
    @Test public void openingDetailsKeepsCatalogMetadataUnchanged() throws Exception {
        Models.Film f=new Models.Film();f.id="a";f.title="原片名";f.subtitle="2026";
        Models.Detail detail=SiteParser.detail("_obj.d={\"title\":\"完整片名\",\"year\":2026,\"diqu\":[\"美国\"],\"leixing\":[\"科幻\"]};",f);
        assertEquals("原片名",f.title);assertEquals("2026",f.subtitle);assertEquals("完整片名",detail.film.title);assertTrue(detail.film.subtitle.contains("科幻"));
    }
}
