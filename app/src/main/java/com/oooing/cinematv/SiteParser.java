package com.oooing.cinematv;

import org.json.*;
import org.jsoup.Jsoup;
import java.util.*;
import java.util.regex.*;

final class SiteParser {
    /** Extract one JSON initializer without evaluating any downloaded JavaScript. */
    static Object assignment(String html,String name) throws JSONException {
        Matcher m=Pattern.compile("_obj\\."+Pattern.quote(name)+"\\s*=\\s*").matcher(html);
        if(!m.find())return null;
        return new JSONTokener(html.substring(m.end())).nextValue();
    }
    static String plain(String html){return Jsoup.parse(html==null?"":html).text();}
    static Models.Catalog catalog(String html,String fallback) throws JSONException {
        return catalog(html, fallback, PosterSource.DEFAULT_BASE);
    }
    static Models.Catalog catalog(String html,String fallback,String imageBase) throws JSONException {
        Models.Catalog c=new Models.Catalog(); Object data=assignment(html,"inlist");
        if(data==null){Object search=assignment(html,"search");if(search instanceof JSONObject){JSONObject list=((JSONObject)search).optJSONObject("l");if(list!=null)appendSearch(c,list,imageBase);return c;}}
        if(data instanceof JSONArray){JSONArray a=(JSONArray)data; for(int i=0;i<a.length();i++)append(c,a.getJSONObject(i),fallback,imageBase);}
        else if(data instanceof JSONObject)append(c,(JSONObject)data,fallback,imageBase);
        return c;
    }
    private static void appendSearch(Models.Catalog c,JSONObject list,String imageBase) throws JSONException {
        JSONArray ids=list.optJSONArray("i"),titles=list.optJSONArray("title"),dirs=list.optJSONArray("d"),years=list.optJSONArray("year");
        if(ids==null||titles==null)return;
        JSONObject ratings=list.optJSONObject("pf");JSONObject douban=ratings==null?null:ratings.optJSONObject("db");JSONArray scores=douban==null?null:douban.optJSONArray("s");
        Set<String> seen=new HashSet<>();
        for(int i=0;i<ids.length();i++){
            Models.Film f=new Models.Film();f.id=ids.getString(i);f.title=plain(titles.optString(i));f.dir=dirs==null?"mv":dirs.optString(i,"mv");
            if(!Arrays.asList("mv","tv","ac").contains(f.dir))continue;
            f.subtitle=years==null?"":years.optString(i);if(scores!=null&&scores.optDouble(i,0)>0)f.score=String.format(Locale.US,"%.1f",scores.optDouble(i));
            f.poster=imageBase+f.key()+"/256.webp";if(seen.add(f.key()))c.films.add(f);
        }
    }
    private static void append(Models.Catalog c,JSONObject o,String fallback,String imageBase) throws JSONException {
        JSONArray ids=o.optJSONArray("i"),titles=o.optJSONArray("t");if(ids==null||titles==null)return;
        Set<String> seen=new HashSet<>();for(Models.Film f:c.films)seen.add(f.key());
        for(int i=0;i<ids.length();i++){
            Models.Film f=new Models.Film();f.id=ids.getString(i);f.title=titles.optString(i);
            Object type=o.opt("ty");f.dir=type instanceof JSONArray?new String[]{"mv","tv","ac"}[Math.max(0,Math.min(2,((JSONArray)type).optInt(i,1)-1))]:o.optString("ty",fallback);
            if(!Arrays.asList("mv","tv","ac").contains(f.dir))f.dir=fallback;
            JSONArray attributes=o.optJSONArray("a"),status=o.optJSONArray("g"),ratings=o.optJSONArray("d");
            String year=attributes!=null&&attributes.optJSONArray(i)!=null?attributes.optJSONArray(i).optString(0):"";
            f.subtitle=year+(status!=null&&!status.optString(i).isEmpty()?"  ·  "+status.optString(i):"");
            if(ratings!=null&&ratings.optDouble(i,0)>0)f.score=String.format(Locale.US,"%.1f",ratings.optDouble(i));
            JSONArray imdb=o.optJSONArray("im");if(imdb!=null&&imdb.optDouble(i,0)>0)f.imdbScore=String.format(Locale.US,"%.1f",imdb.optDouble(i));
            f.poster=imageBase+f.dir+"/"+f.id+"/256.webp";
            if(seen.add(f.key()))c.films.add(f);
        }
    }
    static Models.Detail detail(String html,Models.Film film) throws JSONException {
        return detail(html, film, PosterSource.DEFAULT_BASE);
    }
    static Models.Detail detail(String html,Models.Film film,String imageBase) throws JSONException {
        film=new Models.Film(film);
        JSONObject d=(JSONObject)assignment(html,"d"); if(d==null)throw new JSONException("未找到影片详情");
        Models.Detail out=new Models.Detail();out.film=film;film.title=d.optString("title",film.title);
        film.summary=plain(d.optString("summary"));
        film.subtitle=d.optString("year")+"  ·  "+join(d.optJSONArray("diqu"))+"  ·  "+join(d.optJSONArray("leixing"))+"  "+plain(d.optString("status"));
        film.poster=imageBase+film.dir+"/"+film.id+"/384.webp";out.favorite=d.optInt("fa")==2;
        return out;
    }
    static String join(JSONArray a){if(a==null)return "";List<String> l=new ArrayList<>();for(int i=0;i<a.length();i++)l.add(a.optString(i));return String.join(" / ",l);}
}
