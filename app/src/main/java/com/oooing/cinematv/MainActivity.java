package com.oooing.cinematv;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import com.google.zxing.*;
import com.google.zxing.common.BitMatrix;
import java.net.URLEncoder;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONObject;

public final class MainActivity extends Activity {
    private SiteClient site;private final ExecutorService worker=Executors.newSingleThreadExecutor();private final Handler ui=new Handler(Looper.getMainLooper());
    private LinearLayout root,body,content,headingRow;private TextView status,loadingMessage;private String path="/",section="推荐";private Models.Catalog current;private Models.Detail selected;
    private Button activeNav,detailFavorite,detailLine,catalogFilterButton;private final ArrayList<Button> navigation=new ArrayList<>();private boolean filtersVisible;
    private final Map<String,CatalogFilters> savedFilters=new HashMap<>();
    private int generation=0,selectedLine=0,selectedEpisode=0;private String lastFilm="";private LoginPortal portal;private boolean loginVisible=false;
    private Button voiceToggle,settingsAccount;private boolean settingsVisible,accountVisible;
    private final String[] labels={"推荐","电影","剧集","动漫","搜索","收藏","观看记录","设置"};
    @Override public void onCreate(Bundle b){super.onCreate(b);site=SiteClient.get(this);site.progress=text->ui.post(()->{if(loadingMessage!=null)loadingMessage.setText(text);else if(status!=null)status.setText(text);});TvUi.immersive(this);if(!handleSearchIntent(getIntent()))loadCatalog("/","推荐",1);}
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);handleSearchIntent(intent);}
    @Override protected void onResume(){super.onResume();GlobalVoiceService.sync(this);if(settingsVisible){refreshVoiceSetting();ui.postDelayed(this::refreshVoiceSetting,700);}}
    private boolean handleSearchIntent(Intent intent){
        if(intent==null||!Intent.ACTION_SEARCH.equals(intent.getAction()))return false;
        String query=intent.getStringExtra(SearchManager.QUERY);if(query==null||query.trim().isEmpty())return false;
        long startedAt=intent.getLongExtra(GlobalVoiceService.SEARCH_STARTED_AT,0);intent.removeExtra(SearchManager.QUERY);intent.removeExtra(GlobalVoiceService.SEARCH_STARTED_AT);stopPortal();searchFor(query,startedAt);return true;
    }
    private void searchFor(String text){searchFor(text,0);}
    private void searchFor(String text,long startedAt){
        String query=text.trim();if(query.isEmpty())return;if(query.length()>200)query=query.substring(0,200);
        selected=null;lastFilm="";((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(getWindow().getDecorView().getWindowToken(),0);
        try{loadCatalog("/search?q="+URLEncoder.encode(query,"UTF-8"),"搜索："+query,1,startedAt);}catch(java.io.UnsupportedEncodingException e){throw new IllegalStateException(e);}
    }
    @Override public void onWindowFocusChanged(boolean f){super.onWindowFocusChanged(f);if(f)TvUi.immersive(this);}
    private int d(float n){return TvUi.dp(this,n);}
    private void shell(String heading){
        loginVisible=false;filtersVisible=false;settingsVisible=false;accountVisible=false;voiceToggle=null;loadingMessage=null;navigation.clear();activeNav=null;getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);root=TvUi.column(this);root.setBackgroundColor(TvUi.BG);root.setPadding(d(32),d(24),d(32),d(20));setContentView(root);
        LinearLayout top=TvUi.row(this);TextView logo=TvUi.text(this,"在线影视",20,TvUi.ACCENT);logo.setTypeface(null,1);top.addView(logo,TvUi.lp(this,155,44));
        headingRow=top;TextView title=TvUi.text(this,heading,26,TvUi.TEXT);title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);title.setTypeface(null,1);top.addView(title,new LinearLayout.LayoutParams(0,d(44),1));root.addView(top);
        body=TvUi.row(this);body.setGravity(Gravity.TOP);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout nav=TvUi.column(this);nav.setPadding(0,d(10),d(20),0);body.addView(nav,TvUi.lp(this,155,-1));
        for(String label:labels){Button b=TvUi.button(this,label,()->navigate(label));b.setGravity(Gravity.CENTER_VERTICAL|Gravity.LEFT);LinearLayout.LayoutParams lp=TvUi.lp(this,-1,42);lp.bottomMargin=d(6);nav.addView(b,lp);navigation.add(b);if(label.equals(section)||(label.equals("搜索")&&section.startsWith("搜索"))){b.setSelected(true);activeNav=b;}}
        content=TvUi.column(this);content.setPadding(d(6),d(9),d(2),0);body.addView(content,new LinearLayout.LayoutParams(0,-1,1));
        status=TvUi.text(this,"",15,TvUi.MUTED);status.setSingleLine(true);status.setEllipsize(android.text.TextUtils.TruncateAt.END);status.setPadding(d(161),d(6),0,0);root.addView(status,TvUi.lp(this,-1,28));if(activeNav!=null)activeNav.requestFocus();
    }
    private void navigate(String label){
        selected=null;section=label;
        if(label.equals("搜索")){showSearch();return;}if(label.equals("设置")){showSettings();return;}
        String p=label.equals("电影")?"/mv":label.equals("剧集")?"/tv":label.equals("动漫")?"/ac":label.equals("收藏")?"/user/favorite":label.equals("观看记录")?"history":"/";
        lastFilm="";CatalogFilters filters=savedFilters.get(p);loadCatalog(filters==null?p:filters.path(p),label,1);
    }
    private void loadCatalog(String target,String label,int page){loadCatalog(target,label,page,0);}
    private void loadCatalog(String target,String label,int page,long voiceStartedAt){
        path=target;section=label;selected=null;int ticket=++generation;shell(label);
        if(target.startsWith("/search?")){
            LinearLayout loading=TvUi.column(this);loading.setGravity(Gravity.CENTER);loading.setFocusable(false);
            ProgressBar progress=new ProgressBar(this);progress.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(TvUi.ACCENT));loading.addView(progress,TvUi.lp(this,36,36));
            loadingMessage=TvUi.text(this,"正在搜索…",24,TvUi.TEXT);loadingMessage.setGravity(Gravity.CENTER);loadingMessage.setPadding(0,d(20),0,0);loading.addView(loadingMessage);content.addView(loading,new LinearLayout.LayoutParams(-1,-1));
        }else status.setText("正在加载…");
        if(voiceStartedAt>0)android.util.Log.i("CinemaVoice","search_open elapsed_ms="+(SystemClock.elapsedRealtime()-voiceStartedAt));
        worker.execute(()->{long requestStartedAt=SystemClock.elapsedRealtime();try{Models.Catalog result=target.equals("history")?site.history():site.catalog(target,page);ui.post(()->{if(ticket!=generation||isFinishing())return;current=result;renderCatalog();if(voiceStartedAt>0)android.util.Log.i("CinemaVoice","results_ready elapsed_ms="+(SystemClock.elapsedRealtime()-voiceStartedAt)+" request_ms="+(SystemClock.elapsedRealtime()-requestStartedAt));});}catch(Exception e){ui.post(()->{if(ticket==generation)error(e,()->loadCatalog(target,label,page));});}});
    }
    private void renderCatalog(){
        loadingMessage=null;content.removeAllViews();if(current==null)return;
        String base=filterBase();Button filter=null;catalogFilterButton=null;if(base!=null){filter=TvUi.button(this,"筛选",this::showFilters);filter.setSelected(path.contains("?"));catalogFilterButton=filter;headingRow.addView(filter,TvUi.lp(this,94,42));}
        if(current.films.isEmpty()){TextView empty=TvUi.text(this,"这里暂时没有影片",22,TvUi.MUTED);empty.setPadding(d(10),d(55),0,d(35));content.addView(empty);}
        ScrollView scroll=new ScrollView(this);scroll.setClipToPadding(false);scroll.setPadding(d(4),d(4),d(6),d(8));scroll.setFillViewport(true);
        LinearLayout all=TvUi.column(this);scroll.addView(all);content.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout row=null;View restore=null,first=null;ArrayList<View> cards=new ArrayList<>();
        for(int i=0;i<current.films.size();i++){
            Models.Film f=current.films.get(i);if(i%4==0){row=TvUi.row(this);row.setGravity(Gravity.TOP);all.addView(row);}
            LinearLayout card=TvUi.column(this);card.setId(View.generateViewId());card.setPadding(d(5),d(5),d(5),d(10));card.setBackground(TvUi.focus(this,false));card.setFocusable(true);card.setClickable(true);card.setContentDescription(f.title);card.setOnClickListener(v->openDetail(f));cards.add(card);if(first==null)first=card;
            ImageView poster=TvUi.poster(this);card.addView(poster,TvUi.lp(this,-1,218));Posters.load(poster,f.poster,site);
            TextView name=TvUi.text(this,f.title,18,TvUi.TEXT);name.setSingleLine(true);name.setEllipsize(android.text.TextUtils.TruncateAt.END);name.setPadding(d(6),d(9),d(3),0);card.addView(name,TvUi.lp(this,-1,37));
            TextView meta=TvUi.text(this,(f.score.isEmpty()?"":f.score+"  ·  ")+f.subtitle,14,TvUi.MUTED);meta.setSingleLine(true);meta.setEllipsize(android.text.TextUtils.TruncateAt.END);meta.setPadding(d(6),0,d(2),0);card.addView(meta);
            card.setOnFocusChangeListener((v,focus)->{if(focus){lastFilm=f.key();name.post(()->{if(card.hasFocus())status.setText(name.getLayout()!=null&&name.getLayout().getEllipsisCount(0)>0?f.title:"");});for(Button nav:navigation)nav.setNextFocusRightId(v.getId());}});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,d(290),1);lp.setMargins(d(4),d(4),d(8),d(12));row.addView(card,lp);if(f.key().equals(lastFilm))restore=card;
        }
        for(int i=0;i<cards.size();i++){View card=cards.get(i);if(i%4==0&&activeNav!=null)card.setNextFocusLeftId(activeNav.getId());if(i<4&&filter!=null)card.setNextFocusUpId(filter.getId());if(i>=4)card.setNextFocusUpId(cards.get(i-4).getId());if(i+4<cards.size())card.setNextFocusDownId(cards.get(i+4).getId());}
        if(row!=null&&current.films.size()%4!=0)for(int i=current.films.size()%4;i<4;i++){View blank=new View(this);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,1,1);lp.setMargins(d(4),0,d(8),0);row.addView(blank,lp);}
        if(current.page>1||current.hasNext){LinearLayout paging=TvUi.row(this);if(current.page>1)paging.addView(TvUi.button(this,"上一页",()->loadCatalog(path,section,current.page-1)),TvUi.lp(this,110,40));TextView count=TvUi.text(this,"第 "+current.page+" 页",14,TvUi.MUTED);count.setGravity(Gravity.CENTER);paging.addView(count,TvUi.lp(this,90,40));if(current.hasNext)paging.addView(TvUi.button(this,"下一页",()->loadCatalog(path,section,current.page+1)),TvUi.lp(this,110,40));all.addView(paging);}
        status.setText("");View focus=restore!=null?restore:first;if(focus!=null){focus.requestFocus();if(filter!=null)filter.setNextFocusDownId(focus.getId());}else if(filter!=null)filter.requestFocus();
    }
    private void showSearch(){
        ++generation;shell("搜索");LinearLayout search=TvUi.row(this);EditText input=new EditText(this);input.setSingleLine(true);input.setTextSize(21);input.setTextColor(TvUi.TEXT);input.setHintTextColor(TvUi.MUTED);input.setHint("电影、剧集、动漫");input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);search.addView(input,new LinearLayout.LayoutParams(0,d(54),1));
        Runnable submit=()->searchFor(input.getText().toString());
        Button searchButton=TvUi.button(this,"搜索",submit);search.addView(searchButton,TvUi.lp(this,90,48));input.setNextFocusDownId(searchButton.getId());content.addView(search);input.setOnEditorActionListener((v,action,event)->{submit.run();return true;});input.requestFocus();
    }
    private void showSettings(){
        ++generation;selected=null;section="设置";shell("设置");settingsVisible=true;
        voiceToggle=TvUi.button(this,"",()->{
            boolean enable=!GlobalVoiceService.isEnabled(this);
            if(enable&&!GlobalVoiceService.hasPermission(this)){
                new AlertDialog.Builder(this).setTitle("首次启用需要授权").setMessage("需要一次系统日志读取授权，用于接收小爱识别出的片名。安装时可通过电脑完成，之后电视独立运行。").setPositiveButton("知道了",null).show();return;
            }
            GlobalVoiceService.setEnabled(this,enable);refreshVoiceSetting();ui.postDelayed(this::refreshVoiceSetting,700);
        });
        content.addView(voiceToggle,TvUi.lp(this,340,54));
        TextView guide=TvUi.text(this,"开启后，直接说片名，松开语音键就搜索。\n关闭后恢复小爱原来的操作。",18,TvUi.MUTED);guide.setLineSpacing(d(7),1);guide.setPadding(d(4),d(19),0,d(32));content.addView(guide);
        settingsAccount=TvUi.button(this,"账号与登录",this::account);content.addView(settingsAccount,TvUi.lp(this,340,54));refreshVoiceSetting();voiceToggle.requestFocus();
    }
    private void refreshVoiceSetting(){
        if(!settingsVisible||voiceToggle==null)return;
        boolean enabled=GlobalVoiceService.isEnabled(this);voiceToggle.setText("全局语音搜片："+(enabled?"开启":"关闭"));voiceToggle.setSelected(enabled);
        String state=GlobalVoiceService.status(this);status.setText(enabled&&!"已开启".equals(state)?state:"");
    }
    private void openDetail(Models.Film f){
        lastFilm=f.key();int ticket=++generation;shell(f.title);status.setText("正在加载影片与线路…");
        worker.execute(()->{try{Models.Detail detail=site.detail(f);ui.post(()->{if(ticket!=generation)return;selected=detail;selectedLine=0;selectedEpisode=0;
            restoreSelection();renderDetail();});}catch(Exception e){ui.post(()->{if(ticket==generation)error(e,()->openDetail(f));});}});
    }
    private void restoreSelection(){
        selectedLine=0;selectedEpisode=0;if(selected==null||selected.lines.isEmpty())return;
        android.content.SharedPreferences progress=getSharedPreferences("progress",0);String key=selected.film.key(),line=progress.getString(key+".line","");
        for(int i=0;i<selected.lines.size();i++)if(selected.lines.get(i).id.equals(line))selectedLine=i;
        selectedEpisode=Math.min(progress.getInt(key+".episode",0),selected.lines.get(selectedLine).episodes.size()-1);
    }
    private void renderDetail(){
        content.removeAllViews();Models.Detail detail=selected;LinearLayout hero=TvUi.row(this);hero.setGravity(Gravity.TOP);ImageView poster=TvUi.poster(this);hero.addView(poster,TvUi.lp(this,132,192));Posters.load(poster,detail.film.poster,site);
        LinearLayout description=TvUi.column(this);description.setPadding(d(22),0,0,0);hero.addView(description,new LinearLayout.LayoutParams(0,-2,1));TextView meta=TvUi.text(this,detail.film.subtitle,14,TvUi.MUTED);meta.setMaxLines(2);description.addView(meta);
        TextView summary=TvUi.text(this,detail.film.summary,16,TvUi.TEXT);summary.setMaxLines(4);summary.setEllipsize(android.text.TextUtils.TruncateAt.END);summary.setLineSpacing(d(3),1);summary.setPadding(0,d(12),0,d(16));description.addView(summary);
        LinearLayout actions=TvUi.row(this);Button play=TvUi.button(this,"播放",()->play(selectedLine,selectedEpisode));if(!detail.lines.isEmpty())actions.addView(play,TvUi.lp(this,125,42));
        Button favorite=TvUi.button(this,detail.favorite?"已收藏":"收藏",()->toggleFavorite());detailFavorite=favorite;favorite.setSelected(detail.favorite);LinearLayout.LayoutParams fl=TvUi.lp(this,110,44);fl.leftMargin=d(10);actions.addView(favorite,fl);description.addView(actions);content.addView(hero);
        if(detail.lines.isEmpty()){status.setText("此影片暂时没有在线播放线路");favorite.requestFocus();return;}
        Models.Line line=detail.lines.get(selectedLine);long resume=getSharedPreferences("progress",0).getLong(detail.film.key()+"."+line.id+"."+selectedEpisode,0);play.setText(resume>0?"继续播放":"播放");
        LinearLayout lineRow=TvUi.row(this);lineRow.setPadding(0,d(16),0,d(10));Button lineButton=TvUi.button(this,line.name,()->chooseLine());detailLine=lineButton;lineRow.addView(lineButton,TvUi.lp(this,220,44));TextView total=TvUi.text(this,"  "+line.episodes.size()+" 集",16,TvUi.MUTED);lineRow.addView(total);content.addView(lineRow);
        ScrollView scroll=new ScrollView(this);LinearLayout episodes=TvUi.column(this);scroll.addView(episodes);content.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));LinearLayout row=null;
        for(int i=0;i<line.episodes.size();i++){final int index=i;if(i%6==0){row=TvUi.row(this);episodes.addView(row);}Button ep=TvUi.button(this,line.episodes.get(i),()->play(selectedLine,index));ep.setSelected(i==selectedEpisode);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,d(44),1);lp.setMargins(d(3),d(3),d(5),d(5));row.addView(ep,lp);}
        if(row!=null&&line.episodes.size()%6!=0)for(int i=line.episodes.size()%6;i<6;i++){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,1,1);lp.setMargins(d(3),0,d(5),0);row.addView(new View(this),lp);}
        status.setText("");play.requestFocus();
    }
    private void chooseLine(){String[] names=new String[selected.lines.size()];for(int i=0;i<names.length;i++)names[i]=selected.lines.get(i).name+"  ·  "+selected.lines.get(i).episodes.get(0);TvUi.choices(this,"播放线路",names,selectedLine,(dialog,index)->{selectedLine=index;selectedEpisode=Math.min(selectedEpisode,selected.lines.get(index).episodes.size()-1);dialog.dismiss();renderDetail();detailLine.requestFocus();},null);}
    private void toggleFavorite(){Models.Detail detail=selected;Button button=detailFavorite;button.setEnabled(false);worker.execute(()->{try{boolean result=site.favorite(detail);ui.post(()->{detail.favorite=result;button.setEnabled(true);button.setText(result?"已收藏":"收藏");button.setSelected(result);button.requestFocus();});}catch(Exception e){ui.post(()->{button.setEnabled(true);button.requestFocus();Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();});}});}
    private String filterBase(){if(!Arrays.asList("电影","剧集","动漫").contains(section))return null;String base=path.split("\\?",2)[0];return Arrays.asList("/mv","/tv","/ac").contains(base)?base:null;}
    private void showFilters(){String base=filterBase();if(base==null)return;++generation;shell(section+"筛选");filtersVisible=true;CatalogFilters draft=new CatalogFilters(savedFilters.get(base));content.addView(new FilterPanel(this,base,draft,()->{savedFilters.put(base,draft);lastFilm="";loadCatalog(draft.path(base),section,1);}),new LinearLayout.LayoutParams(-1,-1));}
    private void play(int line,int episode){Models.Playback p=new Models.Playback();p.detail=selected;p.line=line;p.episode=episode;p.position=getSharedPreferences("progress",0).getLong(selected.film.key()+"."+selected.lines.get(line).id+"."+episode,0);Intent intent=new Intent(this,PlaybackActivity.class);intent.putExtra("playback",p);startActivityForResult(intent,1);}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==1&&selected!=null){restoreSelection();if(path.equals("history")&&current!=null&&data!=null){for(Models.Film film:current.films)if(film.key().equals(selected.film.key())){int percent=data.getIntExtra("percent",-1);film.subtitle=data.getStringExtra("episodeLabel")+(percent>=0?"  ·  已看 "+percent+"%":"");}}renderDetail();}}
    private void error(Exception e,Runnable retry){
        if(e instanceof SiteClient.LoginRequired){showLogin();return;}loadingMessage=null;content.removeAllViews();TextView text=TvUi.text(this,e.getMessage()==null?"连接失败，请重试":e.getMessage(),20,TvUi.TEXT);text.setPadding(0,d(40),0,d(20));content.addView(text);Button b=TvUi.button(this,"重试",retry);content.addView(b,TvUi.lp(this,130,45));b.requestFocus();status.setText("可用返回键回到片库");
    }
    private void account(){
        ++generation;shell("账号");accountVisible=true;content.addView(TvUi.text(this,"盗梦空间",24,TvUi.TEXT));TextView info=TvUi.text(this,"与网站共用收藏和观看记录\n记住的密码仅加密保存在这台电视",17,TvUi.MUTED);info.setPadding(0,d(20),0,d(25));content.addView(info);
        Button login=TvUi.button(this,"重新扫码登录",this::showLogin);content.addView(login,TvUi.lp(this,220,46));Button logout=TvUi.button(this,"退出并忘记密码",()->new AlertDialog.Builder(this).setMessage("清除这台电视保存的登录会话和密码？").setPositiveButton("退出",(dlg,w)->{site.logout();showLogin();}).setNegativeButton("返回",null).show());LinearLayout.LayoutParams lp=TvUi.lp(this,220,46);lp.topMargin=d(15);content.addView(logout,lp);login.requestFocus();
    }
    private void showLogin(){
        ++generation;selected=null;shell("登录网站账号");loginVisible=true;stopPortal();getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);content.removeAllViews();
        LinearLayout row=TvUi.row(this);row.setPadding(d(18),d(32),0,0);ImageView qr=new ImageView(this);qr.setBackgroundColor(android.graphics.Color.WHITE);row.addView(qr,TvUi.lp(this,224,224));LinearLayout instructions=TvUi.column(this);instructions.setPadding(d(30),0,0,0);row.addView(instructions,new LinearLayout.LayoutParams(0,-2,1));
        TextView title=TvUi.text(this,"手机扫一扫",30,TvUi.TEXT);title.setTypeface(null,1);instructions.addView(title);TextView guide=TvUi.text(this,"手机与电视连接同一 Wi-Fi\n使用网站账号登录，完成后电视自动进入片库",18,TvUi.MUTED);guide.setLineSpacing(d(7),1);guide.setPadding(0,d(20),0,d(20));instructions.addView(guide);
        TextView address=TvUi.text(this,"正在准备…",13,TvUi.MUTED);instructions.addView(address);Button nativeLogin=TvUi.button(this,"在电视上输入账号",this::nativeLogin);LinearLayout.LayoutParams lp=TvUi.lp(this,220,44);lp.topMargin=d(24);instructions.addView(nativeLogin,lp);content.addView(row);nativeLogin.requestFocus();
        try{portal=new LoginPortal(this,site,()->ui.post(()->{status.setText("登录成功");ui.postDelayed(()->{loadCatalog("/","推荐",1);},600);ui.postDelayed(this::stopPortal,15000);}));String url=portal.url();address.setText(url.substring(0,url.indexOf("/pair")));qr.setImageBitmap(qr(url,440));status.setText("勾选“记住登录”会加密保存密码，可在账号页清除");LoginPortal active=portal;ui.postDelayed(()->{if(portal==active){stopPortal();if(loginVisible){address.setText("二维码已过期，请重新打开登录页");status.setText("返回后重新进入账号页即可刷新二维码");}}},600000);}catch(Exception e){status.setText("扫码暂不可用，可在电视上登录");}
    }
    private Bitmap qr(String text,int size) throws Exception {Map<EncodeHintType,Object> hints=new EnumMap<>(EncodeHintType.class);hints.put(EncodeHintType.MARGIN,2);BitMatrix matrix=new MultiFormatWriter().encode(text,BarcodeFormat.QR_CODE,size,size,hints);Bitmap bitmap=Bitmap.createBitmap(size,size,Bitmap.Config.RGB_565);for(int y=0;y<size;y++)for(int x=0;x<size;x++)bitmap.setPixel(x,y,matrix.get(x,y)?android.graphics.Color.BLACK:android.graphics.Color.WHITE);return bitmap;}
    private void nativeLogin(){
        LinearLayout form=TvUi.column(this);TvUi.pad(form,24);EditText username=new EditText(this);username.setHint("用户名 / 邮件地址");username.setSingleLine(true);username.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);form.addView(username);EditText password=new EditText(this);password.setHint("密码");password.setSingleLine(true);password.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);form.addView(password);CheckBox remember=new CheckBox(this);remember.setText("记住密码，仅保存在此电视");remember.setChecked(true);form.addView(remember);TextView error=TvUi.text(this,"",15,TvUi.ACCENT);form.addView(error);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("登录盗梦空间").setView(form).setPositiveButton("登录",null).setNegativeButton("返回",null).create();dialog.setOnShowListener(dlg->dialog.getButton(-1).setOnClickListener(v->{String user=username.getText().toString().trim(),pass=password.getText().toString();if(user.isEmpty()||pass.isEmpty()){error.setText("请输入账号和密码");return;}dialog.getButton(-1).setEnabled(false);error.setText("正在登录…");worker.execute(()->{try{JSONObject result=site.login(user,pass,remember.isChecked());ui.post(()->{dialog.getButton(-1).setEnabled(true);if(result.optInt("code")==200){password.setText("");dialog.dismiss();stopPortal();loadCatalog("/","推荐",1);}else error.setText(result.optInt("captcha")>0?"网站要求验证码，请使用手机扫码完成":result.optString("msg","登录失败"));});}catch(Exception e){ui.post(()->{dialog.getButton(-1).setEnabled(true);error.setText("登录失败："+e.getMessage());});}});}));dialog.show();
    }
    private void stopPortal(){if(portal!=null){portal.stop();portal=null;}}
    @Override public boolean dispatchKeyEvent(KeyEvent event){if(event.getAction()==KeyEvent.ACTION_DOWN&&event.getKeyCode()==KeyEvent.KEYCODE_MENU&&selected==null&&filterBase()!=null&&!loginVisible){if(filtersVisible)onBackPressed();else showFilters();return true;}return super.dispatchKeyEvent(event);}
    @Override public void onBackPressed(){
        if(filtersVisible){shell(section);renderCatalog();if(catalogFilterButton!=null)catalogFilterButton.requestFocus();return;}
        ++generation;if(selected!=null){selected=null;shell(section);renderCatalog();return;}
        if(loginVisible){stopPortal();account();return;}
        if(accountVisible){showSettings();settingsAccount.requestFocus();return;}
        if(!path.equals("/")||!section.equals("推荐")){loadCatalog("/","推荐",1);return;}
        super.onBackPressed();
    }
    @Override protected void onDestroy(){stopPortal();worker.shutdownNow();site.progress=null;super.onDestroy();}
}
