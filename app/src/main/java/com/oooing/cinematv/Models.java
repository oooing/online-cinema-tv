package com.oooing.cinematv;

import org.json.*;
import java.util.*;
import java.io.Serializable;

final class Models {
    static class Film implements Serializable {
        String id="",dir="mv",title="",subtitle="",summary="",score="",imdbScore="",poster="";
        Film(){}
        Film(Film source){id=source.id;dir=source.dir;title=source.title;subtitle=source.subtitle;summary=source.summary;score=source.score;imdbScore=source.imdbScore;poster=source.poster;}
        String key(){return dir+"/"+id;}
    }
    static class Catalog {final List<Film> films=new ArrayList<>(); int page=1; boolean hasNext;}
    static class Line implements Serializable {
        String id,name; final ArrayList<String> episodes=new ArrayList<>();
    }
    static class Detail implements Serializable {
        Film film; boolean favorite; final ArrayList<Line> lines=new ArrayList<>();
    }
    static class Playback implements Serializable {
        Detail detail; int line,episode; long position;
    }
    static ArrayList<Line> lines(JSONArray data) throws JSONException {
        ArrayList<Line> out=new ArrayList<>(); if(data==null)return out;
        for(int i=0;i<data.length();i++){
            JSONObject o=data.getJSONObject(i); Line l=new Line(); l.id=o.getString("i");l.name=o.getString("t");
            l.episodes.addAll(expandEpisodes(o.optJSONArray("list"))); if(!l.episodes.isEmpty())out.add(l);
        } return out;
    }
    static List<String> expandEpisodes(JSONArray data) throws JSONException {
        List<String> out=new ArrayList<>(); if(data==null)return out;
        for(int i=0;i<data.length();i++){
            Object item=data.get(i); if(!(item instanceof JSONArray)){out.add(String.valueOf(item));continue;}
            JSONArray pair=(JSONArray)item,format=pair.getJSONArray(0); Object number=pair.get(1);
            int first,last; if(number instanceof JSONArray){first=((JSONArray)number).getInt(0);last=((JSONArray)number).getInt(1);}else{first=last=((Number)number).intValue();}
            for(int n=first;n<=last;n++)out.add(format.getString(0)+n+format.getString(1));
        }return out;
    }
}
