package com.oooing.cinematv;

import android.app.*;
import android.os.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.analytics.AnalyticsListener;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.datasource.okhttp.OkHttpDataSource;
import androidx.media3.ui.PlayerView;
import org.json.JSONObject;
import java.util.*;
import java.util.concurrent.*;

public final class PlaybackActivity extends Activity {
    private Models.Playback item;private SiteClient site;private ExoPlayer player;private PlayerView surface;
    private final Handler main=new Handler(Looper.getMainLooper());private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private FrameLayout root;private LinearLayout controls;private TextView title,message,time;private Button pause,quality,episodeButton,nextButton;private SeekBar seek;
    private int generation;private long savedPosition,logAt;private boolean dragging=false,firstFrame=false;
    private final Runnable hide=()->{if(player!=null&&player.isPlaying())controls.setVisibility(View.GONE);};
    private final Runnable tick=new Runnable(){public void run(){if(player!=null){long p=player.getCurrentPosition(),duration=player.getDuration();time.setText(TvUi.time(p)+" / "+TvUi.time(duration));time.setContentDescription("播放进度 "+p/1000+" 秒");if(!dragging&&duration>0)seek.setProgress((int)(p*1000/duration));pause.setText(player.isPlaying()?"暂停":"播放");if(System.currentTimeMillis()-logAt>10000){android.util.Log.i("CinemaTV","PLAYBACK state="+player.getPlaybackState()+" playing="+player.isPlaying()+" position="+p+" duration="+duration+" firstFrame="+firstFrame);logAt=System.currentTimeMillis();saveLocal();}}main.postDelayed(this,1000);}};
    @Override public void onCreate(Bundle b){
        super.onCreate(b);item=(Models.Playback)getIntent().getSerializableExtra("playback");if(item==null){finish();return;}site=SiteClient.get(this);TvUi.immersive(this);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);build();start(item.position,true);main.post(tick);
    }
    private int d(float n){return TvUi.dp(this,n);}
    private void build(){
        root=new FrameLayout(this);root.setBackgroundColor(android.graphics.Color.BLACK);setContentView(root);
        surface=new PlayerView(this);surface.setUseController(false);surface.setKeepContentOnPlayerReset(false);surface.setFocusable(false);root.addView(surface,new FrameLayout.LayoutParams(-1,-1));
        message=TvUi.text(this,"正在连接播放线路…",20,TvUi.TEXT);message.setGravity(Gravity.CENTER);message.setPadding(d(25),d(12),d(25),d(12));message.setBackgroundColor(0xB0000000);FrameLayout.LayoutParams mp=new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER);root.addView(message,mp);
        controls=TvUi.column(this);controls.setPadding(d(32),d(20),d(32),d(24));controls.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x44000000,0xEE0E141B}));FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);root.addView(controls,cp);
        title=TvUi.text(this,"",22,TvUi.TEXT);title.setTypeface(null,1);title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);controls.addView(title);
        LinearLayout timeline=TvUi.row(this);seek=new SeekBar(this);seek.setMax(1000);seek.setProgressTintList(android.content.res.ColorStateList.valueOf(TvUi.ACCENT));seek.setThumbTintList(android.content.res.ColorStateList.valueOf(TvUi.ACCENT));seek.setKeyProgressIncrement(10);timeline.addView(seek,new LinearLayout.LayoutParams(0,d(42),1));time=TvUi.text(this,"00:00 / 00:00",14,TvUi.TEXT);time.setGravity(Gravity.RIGHT);timeline.addView(time,TvUi.lp(this,160,42));controls.addView(timeline);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){dragging=true;main.removeCallbacks(hide);}public void onStopTrackingTouch(SeekBar s){dragging=false;if(player!=null&&player.getDuration()>0)player.seekTo(player.getDuration()*s.getProgress()/1000);scheduleHide();}public void onProgressChanged(SeekBar s,int progress,boolean fromUser){if(fromUser&&!dragging&&player!=null&&player.getDuration()>0){player.seekTo(player.getDuration()*progress/1000);scheduleHide();}}});
        time.setTextSize(16);seek.setOnKeyListener((v,key,event)->{if(event.getAction()==KeyEvent.ACTION_DOWN&&(key==KeyEvent.KEYCODE_DPAD_LEFT||key==KeyEvent.KEYCODE_DPAD_RIGHT)){seekBy(key==KeyEvent.KEYCODE_DPAD_RIGHT?10000:-10000);scheduleHide();return true;}return false;});
        LinearLayout buttons=TvUi.row(this);pause=TvUi.button(this,"暂停",this::toggle);addButton(buttons,pause,86);episodeButton=TvUi.button(this,"选集",this::episodes);addButton(buttons,episodeButton,86);addButton(buttons,TvUi.button(this,"换线",this::lines),86);quality=TvUi.button(this,"画质",this::qualities);addButton(buttons,quality,146);nextButton=TvUi.button(this,"下一集",this::next);addButton(buttons,nextButton,100);addButton(buttons,TvUi.button(this,"重新播放",()->{if(player!=null){player.seekTo(0);player.play();scheduleHide();}}),122);addButton(buttons,TvUi.button(this,"返回",this::finish),86);controls.addView(buttons);pause.requestFocus();
    }
    private void addButton(LinearLayout row,Button button,int width){LinearLayout.LayoutParams lp=TvUi.lp(this,width,48);lp.rightMargin=d(10);row.addView(button,lp);}
    private void start(long position,boolean remoteResume){
        final int ticket=++generation;savedPosition=position;firstFrame=false;message.setText("正在连接 "+currentLine().name+"…");message.setVisibility(View.VISIBLE);controls.setVisibility(View.VISIBLE);main.removeCallbacks(hide);
        if(player!=null){player.release();player=null;}surface.setPlayer(null);quality.setText("画质");Models.Line line=currentLine();int episode=item.episode;
        title.setText(item.detail.film.title+"  ·  "+line.episodes.get(episode)+"  ·  "+line.name);
        episodeButton.setVisibility(line.episodes.size()>1?View.VISIBLE:View.GONE);nextButton.setVisibility(line.episodes.size()>1?View.VISIBLE:View.GONE);nextButton.setEnabled(episode+1<line.episodes.size());
        worker.execute(()->{try{
            String url;long resume=position;
            if(remoteResume&&position<=0){String html=site.get("/py/"+line.id+"/"+(episode+1));Object parsed=SiteParser.assignment(html,"player");if(parsed instanceof JSONObject){JSONObject state=(JSONObject)parsed;url=state.getString("url");resume=state.optLong("seek")*1000;}else url=site.stream(line,episode);}
            else url=site.stream(line,episode);
            final String stream=url;final long startAt=resume;main.post(()->{if(ticket==generation&&!isFinishing())prepare(stream,startAt);});
        }catch(Exception e){main.post(()->{if(ticket==generation){message.setText(e.getMessage()==null?"播放失败，请换线重试":e.getMessage());showControls();android.util.Log.w("CinemaTV","RESOLVE_FAILED "+e.getClass().getSimpleName());}});}});
    }
    private void prepare(String url,long startAt){
        Map<String,String> headers=new HashMap<>();headers.put("Referer",SiteClient.BASE+"/py/"+currentLine().id+"/"+(item.episode+1));
        OkHttpDataSource.Factory data=new OkHttpDataSource.Factory(site.http).setUserAgent(SiteClient.UA).setDefaultRequestProperties(headers);
        DefaultLoadControl buffers=new DefaultLoadControl.Builder().setBufferDurationsMs(15000,45000,1500,3000).setBackBuffer(10000,false).build();
        player=new ExoPlayer.Builder(this).setLoadControl(buffers).setMediaSourceFactory(new DefaultMediaSourceFactory(data)).build();
        player.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),true);player.setHandleAudioBecomingNoisy(true);
        player.addListener(new Player.Listener(){
            @Override public void onPlaybackStateChanged(int state){if(state==Player.STATE_READY){message.setVisibility(View.GONE);scheduleHide();}else if(state==Player.STATE_BUFFERING){message.setText("正在缓冲…");message.setVisibility(View.VISIBLE);}else if(state==Player.STATE_ENDED)next();}
            @Override public void onIsPlayingChanged(boolean playing){pause.setText(playing?"暂停":"播放");android.util.Log.i("CinemaTV","IS_PLAYING "+playing);}
            @Override public void onRenderedFirstFrame(){firstFrame=true;android.util.Log.i("CinemaTV","FIRST_FRAME");}
            @Override public void onVideoSizeChanged(VideoSize size){quality.setText(size.height>0?"画质 "+size.height+"p":"画质");android.util.Log.i("CinemaTV","VIDEO_SIZE "+size.width+"x"+size.height);}
            @Override public void onTracksChanged(Tracks tracks){StringBuilder formats=new StringBuilder();for(VideoChoice choice:videoChoices())formats.append(choice.format.width).append('x').append(choice.format.height).append(' ');android.util.Log.i("CinemaTV","VIDEO_QUALITIES "+formats);}
            @Override public void onPlayerError(PlaybackException e){message.setText("这条线路播放失败，可换线重试\n"+e.getErrorCodeName());message.setVisibility(View.VISIBLE);showControls();android.util.Log.w("CinemaTV","PLAYER_ERROR "+e.getErrorCodeName()+" "+(e.getCause()==null?"":e.getCause().getClass().getSimpleName()));}
        });
        player.addAnalyticsListener(new AnalyticsListener(){@Override public void onVideoDecoderInitialized(EventTime event,String decoder,long timestamp,long duration){android.util.Log.i("CinemaTV","VIDEO_DECODER "+decoder);}@Override public void onAudioDecoderInitialized(EventTime event,String decoder,long timestamp,long duration){android.util.Log.i("CinemaTV","AUDIO_DECODER "+decoder);}});
        surface.setPlayer(player);MediaItem.Builder media=new MediaItem.Builder().setUri(url);if(url.contains(".m3u8"))media.setMimeType(MimeTypes.APPLICATION_M3U8);player.setMediaItem(media.build(),Math.max(0,startAt));player.prepare();player.play();pause.requestFocus();
    }
    private Models.Line currentLine(){return item.detail.lines.get(item.line);}
    private void toggle(){if(player==null)return;if(player.isPlaying()){player.pause();showControls();}else{player.play();scheduleHide();}}
    private void showControls(){controls.setVisibility(View.VISIBLE);pause.requestFocus();scheduleHide();}
    private void scheduleHide(){main.removeCallbacks(hide);if(player!=null&&player.isPlaying())main.postDelayed(hide,5000);}
    private static final class VideoChoice {
        final Tracks.Group group;final int index;final Format format;
        VideoChoice(Tracks.Group group,int index){this.group=group;this.index=index;format=group.getTrackFormat(index);}
        String label(){String label=format.height>0?format.height+"p":"原画";int rate=format.averageBitrate>0?format.averageBitrate:format.peakBitrate;return rate>0?label+String.format(Locale.US," · %.1f Mbps",rate/1000000.0):label;}
    }
    private ArrayList<VideoChoice> videoChoices(){
        ArrayList<VideoChoice> choices=new ArrayList<>();if(player==null)return choices;
        for(Tracks.Group group:player.getCurrentTracks().getGroups())if(group.getType()==C.TRACK_TYPE_VIDEO)for(int i=0;i<group.length;i++)if(group.isTrackSupported(i))choices.add(new VideoChoice(group,i));
        choices.sort((a,b)->Integer.compare(b.format.height,a.format.height));return choices;
    }
    private void qualities(){
        main.removeCallbacks(hide);ArrayList<VideoChoice> choices=videoChoices();
        if(choices.size()<2){
            String message=choices.isEmpty()?"视频加载完成后可查看画质。":"当前线路只提供 "+(choices.get(0).format.height>0?choices.get(0).format.height+"p":"原画")+"。可换线尝试其他片源。";
            AlertDialog dialog=new AlertDialog.Builder(this).setTitle("画质").setMessage(message).setPositiveButton("返回",null).setOnDismissListener(dlg->scheduleHide()).show();TvUi.styleDialog(this,dialog);return;
        }
        String[] labels=new String[choices.size()+1];labels[0]="自动";int selected=0;
        for(int i=0;i<choices.size();i++){VideoChoice choice=choices.get(i);labels[i+1]=choice.label();TrackSelectionOverride override=player.getTrackSelectionParameters().overrides.get(choice.group.getMediaTrackGroup());if(override!=null&&override.trackIndices.contains(choice.index))selected=i+1;}
        TvUi.choices(this,"画质",labels,selected,(dlg,index)->{
            TrackSelectionParameters.Builder parameters=player.getTrackSelectionParameters().buildUpon().clearOverridesOfType(C.TRACK_TYPE_VIDEO);
            if(index>0){VideoChoice choice=choices.get(index-1);parameters.setOverrideForType(new TrackSelectionOverride(choice.group.getMediaTrackGroup(),choice.index));}
            player.setTrackSelectionParameters(parameters.build());android.util.Log.i("CinemaTV","QUALITY_SELECTED "+labels[index]+" position="+player.getCurrentPosition());dlg.dismiss();
        },this::scheduleHide);
    }
    private void episodes(){main.removeCallbacks(hide);String[] names=currentLine().episodes.toArray(new String[0]);TvUi.choices(this,"选择集数",names,item.episode,(dlg,index)->{saveLocal();sync();item.episode=index;dlg.dismiss();start(0,false);},this::scheduleHide);}
    private void lines(){main.removeCallbacks(hide);String[] names=new String[item.detail.lines.size()];for(int i=0;i<names.length;i++){Models.Line l=item.detail.lines.get(i);names[i]=l.name+"  ·  "+l.episodes.get(0);}
        TvUi.choices(this,"切换线路",names,item.line,(dlg,index)->{long position=player==null?savedPosition:player.getCurrentPosition();saveLocal();item.line=index;item.episode=Math.min(item.episode,currentLine().episodes.size()-1);dlg.dismiss();start(position,false);},this::scheduleHide);
    }
    private void next(){if(item.episode+1>=currentLine().episodes.size()){Toast.makeText(this,"已经是最后一集",Toast.LENGTH_SHORT).show();showControls();return;}saveLocal();sync();item.episode++;start(0,false);}
    private void seekBy(long delta){if(player==null)return;long end=player.getDuration();long target=Math.max(0,player.getCurrentPosition()+delta);if(end>0)target=Math.min(target,Math.max(0,end-1000));player.seekTo(target);android.util.Log.i("CinemaTV","SEEK "+target);message.setText(TvUi.time(target));message.setVisibility(View.VISIBLE);main.postDelayed(()->{if(player!=null&&player.getPlaybackState()==Player.STATE_READY)message.setVisibility(View.GONE);},1200);}
    private void saveLocal(){if(player==null)return;long position=player.getCurrentPosition();if(position<0)return;savedPosition=position;String key=item.detail.film.key();getSharedPreferences("progress",0).edit().putLong(key+"."+currentLine().id+"."+item.episode,position).putString(key+".line",currentLine().id).putInt(key+".episode",item.episode).apply();}
    private void sync(){if(player==null)return;long position=player.getCurrentPosition(),duration=player.getDuration();Models.Playback snapshot=new Models.Playback();snapshot.detail=item.detail;snapshot.line=item.line;snapshot.episode=item.episode;worker.execute(()->{try{site.saveHistory(snapshot,position,duration);android.util.Log.i("CinemaTV","HISTORY_SYNCED");}catch(Exception e){android.util.Log.w("CinemaTV","HISTORY_SYNC_FAILED "+e.getClass().getSimpleName());}});}
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        if(event.getAction()==KeyEvent.ACTION_DOWN){int key=event.getKeyCode();
            if(key==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE){toggle();return true;}
            if(key==KeyEvent.KEYCODE_MEDIA_PLAY){if(player!=null)player.play();return true;}
            if(key==KeyEvent.KEYCODE_MEDIA_PAUSE){if(player!=null)player.pause();showControls();return true;}
            if(controls.getVisibility()!=View.VISIBLE){
                if(key==KeyEvent.KEYCODE_DPAD_CENTER||key==KeyEvent.KEYCODE_ENTER){toggle();return true;}
                if(key==KeyEvent.KEYCODE_DPAD_LEFT||key==KeyEvent.KEYCODE_DPAD_RIGHT){seekBy(key==KeyEvent.KEYCODE_DPAD_RIGHT?10000:-10000);return true;}
                if(key==KeyEvent.KEYCODE_DPAD_UP||key==KeyEvent.KEYCODE_DPAD_DOWN||key==KeyEvent.KEYCODE_MENU){showControls();return true;}
            }else scheduleHide();
        }return super.dispatchKeyEvent(event);
    }
    @Override public void onBackPressed(){if(controls.getVisibility()==View.VISIBLE&&player!=null&&player.isPlaying()){controls.setVisibility(View.GONE);return;}finish();}
    @Override public void finish(){
        if(item!=null&&player!=null){Intent result=new Intent();result.putExtra("episodeLabel",currentLine().episodes.get(item.episode));long duration=player.getDuration();result.putExtra("percent",duration>0?(int)Math.round(player.getCurrentPosition()*100.0/duration):-1);setResult(RESULT_OK,result);}super.finish();
    }
    @Override protected void onPause(){saveLocal();sync();if(player!=null)player.pause();super.onPause();}
    @Override protected void onResume(){super.onResume();TvUi.immersive(this);}
    @Override protected void onDestroy(){++generation;main.removeCallbacksAndMessages(null);if(player!=null){player.release();player=null;}worker.shutdown();super.onDestroy();}
}
