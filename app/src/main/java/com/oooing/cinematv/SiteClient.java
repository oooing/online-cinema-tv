package com.oooing.cinematv;

import android.content.Context;
import android.content.SharedPreferences;
import okhttp3.*;
import org.json.*;
import java.io.*;
import java.math.BigInteger;
import java.util.*;
import java.util.concurrent.TimeUnit;

final class SiteClient {
    static final String BASE="https://www.xn--10vr61a3xc5x3b.com";
    static final String UA="Mozilla/5.0 (Linux; Android 6.0.1) AppleWebKit/537.36 Chrome/112.0.0.0 Safari/537.36";
    private static SiteClient instance;
    final OkHttpClient http;
    final Vault vault;
    private final SessionJar jar;
    private final SharedPreferences posterSettings;
    private volatile String posterBase;
    private long posterRetryAfter;
    interface Progress {void update(String text);}
    volatile Progress progress;
    static synchronized SiteClient get(Context context){if(instance==null)instance=new SiteClient(context);return instance;}
    private SiteClient(Context context){
        vault=new Vault(context);jar=new SessionJar(vault);
        posterSettings = context.getSharedPreferences("posters", Context.MODE_PRIVATE);
        posterBase = posterSettings.getString("base", PosterSource.DEFAULT_BASE);
        OkHttpClient.Builder builder=new OkHttpClient.Builder().cookieJar(jar).connectTimeout(18,TimeUnit.SECONDS).readTimeout(30,TimeUnit.SECONDS);
        TlsSupport.configure(context,builder);http=builder.build();
    }
    static class LoginRequired extends IOException {LoginRequired(String text){super(text);}}
    void report(String text){if(progress!=null)progress.update(text);}
    Request.Builder request(String path){return new Request.Builder().url(path.startsWith("http")?path:BASE+path).header("User-Agent",UA).header("Referer",BASE+"/");}
    String raw(String path) throws IOException {try(Response r=http.newCall(request(path).build()).execute()){if(!r.isSuccessful())throw new IOException("网站返回 "+r.code());return r.body().string();}}
    String post(String path,Map<String,String> fields) throws IOException {
        FormBody.Builder b=new FormBody.Builder();for(Map.Entry<String,String> e:fields.entrySet())b.add(e.getKey(),e.getValue());
        try(Response r=http.newCall(request(path).header("Origin",BASE).post(b.build()).build()).execute()){if(!r.isSuccessful())throw new IOException("网站返回 "+r.code());return r.body().string();}
    }
    static boolean challenge(String body){return body.contains("pow-scope")||body.contains("\"refresh\":1")||body.contains("\"refresh\": 1");}
    synchronized void verify() throws Exception {
        report("正在验证网站连接…");JSONObject c=new JSONObject(raw("/res/pow"));
        BigInteger n=new BigInteger(c.getString("N"),16),y=new BigInteger(c.getString("x"),16);int steps=c.getInt("t");
        long start=System.currentTimeMillis();
        if(Thread.currentThread().isInterrupted())throw new InterruptedException();
        y=ProofOfWork.solve(y,n,steps);
        if(Thread.currentThread().isInterrupted())throw new InterruptedException();
        long remaining=3000-(System.currentTimeMillis()-start);if(remaining>0)Thread.sleep(remaining);
        JSONObject result=new JSONObject(post("/res/pow",Collections.singletonMap("y",y.toString(16))));
        if(!result.optBoolean("success"))throw new IOException("网站连接验证未通过，请重试");
    }
    synchronized String get(String path) throws Exception {
        String data=raw(path);if(challenge(data)){verify();data=raw(path);}
        if(data.contains("HTML('nologin')")||data.contains("未登录，访问受限")){
            String saved=vault.get("credentials");
            if(saved.isEmpty())throw new LoginRequired("请先登录网站账号");
            JSONObject credentials=new JSONObject(saved);report("正在恢复登录…");
            JSONObject result=login(credentials.getString("username"),credentials.getString("password"),true);
            if(result.optInt("code")!=200)throw new LoginRequired(result.optString("msg","请重新扫码登录"));
            data=raw(path);
        }
        if(challenge(data))throw new IOException("网站连接验证尚未完成");
        if(data.contains("HTML('nologin')"))throw new LoginRequired("登录已失效，请重新登录");
        return data;
    }
    synchronized JSONObject login(String user,String password,boolean remember) throws Exception {
        return login(user,password,remember,"");
    }
    synchronized JSONObject login(String user,String password,boolean remember,String code) throws Exception {
        if(code.isEmpty()){String page=raw("/user/login");if(challenge(page))verify();}
        Map<String,String> form=new LinkedHashMap<>();form.put("username",user);form.put("password",password);form.put("siteid","1");form.put("dosubmit","1");form.put("cookietime",remember?"10506240":"");form.put("code",code);
        String body=post("/user/login",form);if(challenge(body)){verify();body=post("/user/login",form);}
        JSONObject result=new JSONObject(body);
        if(result.optInt("code")==200)remember(user,password,remember);
        return result;
    }
    void remember(String user,String password,boolean remember) throws Exception {
        if(remember){JSONObject c=new JSONObject();c.put("username",user);c.put("password",password);vault.put("credentials",c.toString());}
        else vault.put("credentials","");
    }
    Models.Catalog catalog(String path,int page) throws Exception {
        String target=path+(page>1?(path.contains("?")?"&":"?")+"page="+page:"");
        String html=get(target);
        refreshPosterSource(html);
        Models.Catalog c=SiteParser.catalog(html,"mv",posterBase);c.page=page;
        if(target.contains("imdb=1"))for(Models.Film film:c.films){String score=film.dir.equals("ac")?film.score:film.imdbScore;film.score=score.isEmpty()?"":"IMDb "+score;}
        Object pagination=SiteParser.assignment(html,"page");c.hasNext=pagination instanceof JSONObject&&page<((JSONObject)pagination).optInt("pages");
        return c;
    }
    Models.Detail detail(Models.Film film) throws Exception {
        String html = get("/"+film.key());
        refreshPosterSource(html);
        Models.Detail d=SiteParser.detail(html,film,posterBase);
        JSONObject data=new JSONObject(get("/res/downurl/"+film.key()));d.lines.addAll(Models.lines(data.optJSONArray("playlist")));return d;
    }
    String stream(Models.Line line,int episode) throws Exception {
        JSONObject data=new JSONObject(get("/res/py/"+line.id+"/"+(episode+1)));String url=data.optString("url");
        if(url.isEmpty())throw new IOException(data.optString("msg","这条线路暂不可用，请换线"));
        if(!url.startsWith("https://")&&!url.startsWith("http://"))throw new IOException("该线路没有可直接播放的视频地址");
        return url;
    }
    boolean favorite(Models.Detail d) throws Exception {
        JSONObject result=new JSONObject(get("/res/favorite/"+(d.favorite?"del/":"add/")+d.film.key()));
        if(result.optInt("code")!=200)throw new IOException(result.optString("msg","收藏未保存"));return !d.favorite;
    }
    void saveHistory(Models.Playback p,long position,long duration) throws Exception {
        Map<String,String> values=new LinkedHashMap<>();values.put("id",p.detail.lines.get(p.line).id);values.put("s",String.valueOf(p.episode+1));values.put("time",String.valueOf(position/1000));values.put("to",String.valueOf(duration>0?Math.round(position*100.0/duration):0));
        String data=post("/res/historys/add",values);if(challenge(data)){verify();post("/res/historys/add",values);}
    }
    Models.Catalog history() throws Exception {
        JSONArray a=new JSONArray(get("/res/historys"));Models.Catalog c=new Models.Catalog();
        for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);Models.Film f=new Models.Film();f.id=o.optString("bid");f.dir=o.optString("dir","mv");f.title=o.optString("title");f.subtitle=o.optString("tt")+"  ·  已看 "+o.optInt("to")+"%";f.poster=posterBase+f.key()+"/256.webp";if(!f.id.isEmpty())c.films.add(f);}
        return c;
    }
    private synchronized void refreshPosterSource(String html) {
        String config = PosterSource.configUrl(html, BASE);
        long now = System.currentTimeMillis();
        boolean unchanged = config.equals(posterSettings.getString("config", ""));
        long age = now - posterSettings.getLong("checked_at", 0);
        if (config.isEmpty() || now < posterRetryAfter
                || (unchanged && age >= 0 && age < TimeUnit.DAYS.toMillis(1))) return;

        // A missing configuration must not prevent browsing or discard the last working host.
        posterRetryAfter = now + TimeUnit.MINUTES.toMillis(1);
        try {
            Call call = http.newCall(request(config).build());
            call.timeout().timeout(4, TimeUnit.SECONDS);
            try (Response response = call.execute()) {
                if (!response.isSuccessful() || response.body() == null) return;
                String updated = PosterSource.imageBase(response.body().string());
                if (updated.isEmpty()) return;
                posterBase = updated;
                posterSettings.edit().putString("base", updated).putString("config", config)
                        .putLong("checked_at", now).apply();
                android.util.Log.i("CinemaTV", "POSTER_CONFIG_UPDATED host=" + HttpUrl.get(updated).host());
            }
        } catch (IOException e) {
            android.util.Log.w("CinemaTV", "POSTER_CONFIG_FAILED " + e.getClass().getSimpleName());
        }
    }
    void logout(){jar.clear();vault.clear();}
    static final class SessionJar implements CookieJar {
        final ArrayList<Cookie> cookies=new ArrayList<>();final Vault vault;
        SessionJar(Vault v){vault=v;try{JSONArray a=new JSONArray(vault.get("cookies"));for(int i=0;i<a.length();i++){Cookie c=Cookie.parse(HttpUrl.get(BASE),a.getString(i));if(c!=null)cookies.add(c);}}catch(Exception ignored){}}
        public synchronized void saveFromResponse(HttpUrl url,List<Cookie> incoming){
            for(Cookie c:incoming){cookies.removeIf(old->old.name().equals(c.name())&&old.domain().equals(c.domain())&&old.path().equals(c.path()));cookies.add(c);}
            persist();
        }
        public synchronized List<Cookie> loadForRequest(HttpUrl url){List<Cookie> result=new ArrayList<>();for(Cookie c:cookies)if(c.expiresAt()>System.currentTimeMillis()&&c.matches(url))result.add(c);return result;}
        void persist(){try{JSONArray a=new JSONArray();for(Cookie c:cookies)a.put(c.toString());vault.put("cookies",a.toString());}catch(Exception e){android.util.Log.w("CinemaTV","Session persistence unavailable");}}
        synchronized void clear(){cookies.clear();}
    }
}
