package com.oooing.cinematv;

import java.net.URLEncoder;
import java.util.*;

/** The website's documented-by-page query fields, independent of the TV view. */
final class CatalogFilters {
    final LinkedHashMap<String,String> values=new LinkedHashMap<>();
    final LinkedHashSet<String> genres=new LinkedHashSet<>(),excluded=new LinkedHashSet<>();
    CatalogFilters(){}
    CatalogFilters(CatalogFilters source){if(source!=null){values.putAll(source.values);genres.addAll(source.genres);excluded.addAll(source.excluded);}}
    String get(String key){return values.getOrDefault(key,"");}
    void set(String key,String value){if(value==null||value.isEmpty())values.remove(key);else values.put(key,value);}
    void toggleGenre(String name,boolean exclude){Set<String> selected=exclude?excluded:genres;if(!selected.remove(name)){selected.add(name);(exclude?genres:excluded).remove(name);}}
    void clear(){values.clear();genres.clear();excluded.clear();}
    String path(String base){
        LinkedHashMap<String,String> query=new LinkedHashMap<>();
        if(!genres.isEmpty())query.put("genre",String.join("_",genres));if(genres.size()>1)query.put("genres","1");
        if(!excluded.isEmpty())query.put("excl_genre",String.join("_",excluded));query.putAll(values);
        StringBuilder result=new StringBuilder(base);for(Map.Entry<String,String> e:query.entrySet())if(!e.getValue().isEmpty()){
            try{result.append(result.indexOf("?")<0?'?':'&').append(e.getKey()).append('=').append(URLEncoder.encode(e.getValue(),"UTF-8"));}catch(java.io.UnsupportedEncodingException impossible){throw new AssertionError(impossible);}
        }return result.toString();
    }
}
