package com.oooing.cinematv;

import fi.iki.elonen.NanoHTTPD;
import okhttp3.*;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.security.SecureRandom;
import java.util.*;
import android.content.Context;

/** Short-lived LAN login portal. Remote website cookies never go to the phone. */
final class LoginPortal extends NanoHTTPD {
    interface Listener {void signedIn();}
    final SiteClient client;final Listener listener;final String token;final String template;volatile boolean completed;
    LoginPortal(Context context,SiteClient client,Listener listener) throws IOException {
        super(9087);this.client=client;this.listener=listener;byte[] random=new byte[24];new SecureRandom().nextBytes(random);
        token=android.util.Base64.encodeToString(random,android.util.Base64.NO_WRAP|android.util.Base64.URL_SAFE|android.util.Base64.NO_PADDING);
        try(InputStream input=context.getAssets().open("login.html");ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buffer=new byte[4096];int count;while((count=input.read(buffer))!=-1)out.write(buffer,0,count);template=out.toString("UTF-8");
        }
        start(12000,false);
    }
    String url(){return "http://"+address()+":9087/pair?key="+token;}
    static String address(){
        try{for(NetworkInterface n:Collections.list(NetworkInterface.getNetworkInterfaces()))for(InetAddress a:Collections.list(n.getInetAddresses()))if(a instanceof Inet4Address&&!a.isLoopbackAddress()&&a.isSiteLocalAddress())return a.getHostAddress();}catch(Exception ignored){}
        return "127.0.0.1";
    }
    @Override protected boolean useGzipWhenAccepted(Response r){return false;}
    @Override public Response serve(IHTTPSession s){
        Response result;
        try{result=handle(s);}catch(Exception e){
            android.util.Log.w("CinemaTV","PORTAL_ERROR "+e.getClass().getSimpleName());
            result=s.getHeaders().getOrDefault("accept","").contains("application/json")
                ?newFixedLengthResponse(Response.Status.INTERNAL_ERROR,"application/json; charset=utf-8","{\"code\":500,\"msg\":\"连接网站失败，请稍后重试\"}")
                :html("<h1>连接网站失败</h1><p>电视已收到请求，请稍后重试。</p>");
        }
        result.addHeader("Cache-Control","no-store");
        android.util.Log.i("CinemaTV","PORTAL "+s.getMethod()+" "+s.getUri()+" status="+result.getStatus().getRequestStatus()+" peer="+s.getRemoteIpAddress());
        return result;
    }
    private Response handle(IHTTPSession s) throws Exception {
            String path=s.getUri();
            if(path.equals("/pair")){
                if(!token.equals(s.getParms().get("key")))return text(Response.Status.FORBIDDEN,"配对码已失效，请扫描电视当前二维码");
                Response r=completed?html("<h1>登录完成</h1><p>可以关闭此页面，返回电视。</p>"):localLogin("电视连接正常");
                r.addHeader("Set-Cookie","tvpair="+token+"; Path=/; HttpOnly; SameSite=Lax");return r;
            }
            if(path.equals("/")&&!completed)return html("<h1>电视连接正常</h1><p>请扫描电视当前显示的二维码登录。</p>");
            String cookie=s.getHeaders().getOrDefault("cookie","");
            if(!token.equals(s.getParms().get("key"))&&!Arrays.asList(cookie.split(";\\s*")).contains("tvpair="+token))return text(Response.Status.FORBIDDEN,"请扫描电视当前二维码");
            if(completed)return html("<h1>登录完成</h1><p>可以关闭此页面，返回电视。</p>");
            if(path.equals("/tv/login")&&s.getMethod()==Method.POST){
                s.parseBody(new HashMap<>());Map<String,String> fields=s.getParms();
                String user=fields.getOrDefault("username","").trim(),password=fields.getOrDefault("password","");
                JSONObject result=user.isEmpty()||password.isEmpty()?new JSONObject("{\"code\":400,\"msg\":\"请输入账号和密码\"}")
                    :client.login(user,password,!fields.getOrDefault("cookietime","").isEmpty(),fields.getOrDefault("code",""));
                if(result.optInt("code")==200){completed=true;listener.signedIn();}
                if(s.getHeaders().getOrDefault("accept","").contains("application/json"))return newFixedLengthResponse(Response.Status.OK,"application/json; charset=utf-8",result.toString());
                if(completed)return html("<h1>登录成功</h1><p>可以关闭此页面，返回电视。</p>");
                return localLogin(result.optInt("captcha")>0?"网站要求验证码，请启用浏览器 JavaScript 后重新打开二维码。":result.optString("msg","登录失败，请重试"));
            }
            boolean asset=path.startsWith("/static/");
            if(!(asset||path.equals("/user/login")||path.startsWith("/res/captcha/")||path.equals("/res/pow")||path.equals("/favicon.png")))return text(Response.Status.NOT_FOUND,"请返回电视登录页面");
            String target=path;
            Request.Builder req=client.request(asset?"https://static.1234cdn.com"+target:target);
            Map<String,String> fields=new HashMap<>();
            if(s.getMethod()==Method.POST){
                s.parseBody(new HashMap<>());fields.putAll(s.getParms());fields.remove("key");
                FormBody.Builder form=new FormBody.Builder();for(Map.Entry<String,String> e:fields.entrySet())form.add(e.getKey(),e.getValue());
                req.header("Origin",SiteClient.BASE).header("Referer",SiteClient.BASE+"/user/login").post(form.build());
            }
            if(path.equals("/user/login")&&s.getMethod()==Method.GET){String page=client.raw(path);if(SiteClient.challenge(page))client.verify();}
            try(okhttp3.Response upstream=client.http.newCall(req.build()).execute()){
                byte[] bytes=upstream.body().bytes();String contentType=upstream.header("Content-Type","application/octet-stream");
                if(path.equals("/user/login")&&s.getMethod()==Method.POST){
                    JSONObject result=new JSONObject(new String(bytes,"UTF-8"));
                    if(result.optInt("code")==200){client.remember(fields.getOrDefault("username",""),fields.getOrDefault("password",""),!fields.getOrDefault("cookietime","").isEmpty());completed=true;listener.signedIn();}
                }
                if(contentType.contains("text/html")){
                    String body=new String(bytes,"UTF-8");
                    String notice="<div style=\"position:fixed;z-index:2147483647;left:0;right:0;top:0;background:#17212a;color:#d9efbb;padding:10px;text-align:center;font:14px sans-serif\">在线影视 TV · 正在登录盗梦空间账号 · 密码仅加密保存到电视</div>";
                    body=body.replace("<body>","<body>"+notice).replace("width=1320","width=device-width,initial-scale=1")
                        .replace("https://static.1234cdn.com/static/","/static/")
                        .replace("//static.1234cdn.com/static/","/static/")
                        .replace("src=\"//","src=\"https://").replace("href=\"//","href=\"https://");
                    bytes=body.getBytes("UTF-8");
                }
                Response r=newFixedLengthResponse(Response.Status.lookup(upstream.code()),contentType,new ByteArrayInputStream(bytes),bytes.length);
                r.addHeader("Cache-Control","no-store");return r;
            }
    }
    private Response localLogin(String status){return newFixedLengthResponse(Response.Status.OK,"text/html; charset=utf-8",template.replace("__PAIR_KEY__",token).replace("__STATUS__",escape(status)));}
    private static String escape(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;");}
    static Response text(Response.Status status,String body){return newFixedLengthResponse(status,"text/plain; charset=utf-8",body);}
    static Response html(String body){return newFixedLengthResponse("<!doctype html><meta charset=utf-8><meta name=viewport content=\"width=device-width,initial-scale=1\"><body style=\"background:#10171e;color:#eef3f0;font:20px sans-serif;padding:30px\">"+body);}
}
