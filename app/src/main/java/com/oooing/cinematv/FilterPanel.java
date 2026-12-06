package com.oooing.cinematv;

import android.app.*;
import android.view.*;
import android.widget.*;
import android.text.InputType;
import java.util.*;

/** Remote-first filters: six common choices, additional conditions one level below. */
final class FilterPanel extends LinearLayout {
    private final Activity activity;private final String category;private final CatalogFilters filters;private final Runnable apply;
    private LinearLayout fields;private boolean more=false;private Button moreButton,applyButton;private int count;
    private static final String[] MOVIE_GENRES="剧情,科幻,动作,喜剧,爱情,冒险,儿童,歌舞,音乐,奇幻,动画,恐怖,惊悚,丧尸,战争,传记,纪录,犯罪,悬疑,西部,灾难,古装,武侠,家庭,短片,校园,文艺,运动,青春,同性,励志,人性,美食,女性,治愈,历史,真人秀,脱口秀".split(",");
    private static final String[] ANIME_GENRES="剧情,萌系,科幻,日常,战斗,战争,热血,机战,游戏,搞笑,恋爱,后宫,百合,基腐,冒险,儿童,歌舞,音乐,奇幻,恐怖,惊悚,犯罪,悬疑,西部,灾难,古装,武侠,泡面,校园,运动,青春,美食,治愈,致郁,励志,历史,纪录,异世界".split(",");
    FilterPanel(Activity activity,String category,CatalogFilters filters,Runnable apply){super(activity);this.activity=activity;this.category=category;this.filters=filters;this.apply=apply;setOrientation(VERTICAL);build();}
    private int d(int n){return TvUi.dp(activity,n);}
    private void build(){
        removeAllViews();LinearLayout actions=TvUi.row(activity);Button go=TvUi.button(activity,"查看结果",apply);applyButton=go;actions.addView(go,TvUi.lp(activity,150,46));Button clear=TvUi.button(activity,"重置",()->{filters.clear();build();});LayoutParams cl=TvUi.lp(activity,100,46);cl.leftMargin=d(12);actions.addView(clear,cl);addView(actions);
        ScrollView scroll=new ScrollView(activity);scroll.setPadding(0,d(16),0,0);fields=TvUi.column(activity);scroll.addView(fields);addView(scroll,new LayoutParams(-1,0,1));count=0;
        field("类型",filters.genres.isEmpty()?"全部":String.join("、",filters.genres),()->genres(false));
        field("年代",yearLabel(),this::years);
        field("地区",value("region","全部"),()->options("地区","region",("全部,海外,欧美,亚洲,美国,日本,韩国,英国,法国,德国,印度,泰国,瑞典,巴西,大陆,香港,台湾,加拿大,俄罗斯,意大利,西班牙,澳大利亚,自定义…").split(","),null));
        field("语言",value("lang","全部"),()->options("语言","lang",("全部,英语,法语,国语,粤语,日语,韩语,泰语,德语,俄语,闽南语,丹麦语,波兰语,瑞典语,印地语,挪威语,意大利语,西班牙语,无对白,自定义…").split(","),null));
        String[] sortNames={"添加时间","更新时间",category.equals("/mv")?"上映时间":"首播时间","评分最高","评分人数","评分总人数","综合评分","在线最多","磁力最多","网盘最多","随机"};String[] sortValues={"","uptime","date","score","number","numbers","cscore","zx","bt","wp","rand"};
        field("排序",label("sort",sortNames,sortValues),()->options("排序","sort",sortNames,sortValues));
        field("画质",value("quality","全部"),()->options("画质","quality",new String[]{"全部","720P","1080P","4K","8K","3D","BD","HDR","DV","原盘"},null));
        moreButton=TvUi.button(activity,more?"收起更多筛选":"更多筛选",()->{more=!more;build();moreButton.requestFocus();});LayoutParams ml=TvUi.lp(activity,-1,46);ml.setMargins(d(4),d(6),d(8),d(12));fields.addView(moreButton,ml);
        if(more){
            field("排除类型",filters.excluded.isEmpty()?"无":String.join("、",filters.excluded),()->genres(true));
            String[] states=category.equals("/mv")?new String[]{"默认","预告","枪版"}:new String[]{"默认","预告","连载","完结"};String[] stateValues=category.equals("/mv")?new String[]{"","预告","抢先版"}:new String[]{"","预告","连载","完结"};
            field("状态",label("status",states,stateValues),()->options("状态","status",states,stateValues));
            field("资源",value("res","全部"),()->options("资源","res",new String[]{"全部","在线","磁力","网盘"},null));
            field("评分",filters.get("rrange").isEmpty()?"不限":filters.get("rrange").replace('_','–'),this::scores);
            field("评分人数",filters.get("srange").isEmpty()?"不限":"大于 "+filters.get("srange"),()->options("评分人数","srange",new String[]{"不限","100 人以上","1000 人以上","1 万人以上","10 万人以上","100 万人以上","自定义…"},new String[]{"","100","1000","10000","100000","1000000","custom"}));
            field("时间",filters.get("trange").isEmpty()?"不限":filters.get("trange")+" 天内",this::time);
            field("评分来源",filters.get("imdb").isEmpty()?"豆瓣":"IMDb",()->options("评分来源","imdb",new String[]{"豆瓣","IMDb"},new String[]{"","1"}));
        }
        go.requestFocus();
    }
    private LinearLayout currentRow;
    private void field(String name,String value,Runnable edit){
        if(count%2==0){currentRow=TvUi.row(activity);currentRow.setGravity(Gravity.TOP);fields.addView(currentRow);}Button button=TvUi.button(activity,name+"  "+value,edit);button.setGravity(Gravity.CENTER_VERTICAL|Gravity.LEFT);if(count<2)button.setNextFocusUpId(applyButton.getId());LayoutParams lp=new LayoutParams(0,d(48),1);lp.setMargins(d(4),0,d(8),d(10));currentRow.addView(button,lp);count++;
        if(more&&name.equals("评分来源"))currentRow.addView(new View(activity),new LayoutParams(0,1,1));
    }
    private String value(String key,String defaultValue){return filters.get(key).isEmpty()?defaultValue:filters.get(key);}
    private String label(String key,String[] names,String[] values){int index=Arrays.asList(values).indexOf(filters.get(key));return index<0?filters.get(key):names[index];}
    private String yearLabel(){String y=filters.get("year");if(y.equals("3"))return "近三年";if(y.equals("1"))return "更早";if(Arrays.asList("120","110","100","90","80","70","60").contains(y))return String.format(Locale.US,"%02d年代",Integer.parseInt(y)%100);return y.isEmpty()?"全部":y;}
    private void options(String name,String key,String[] names,String[] explicit){
        String[] values=explicit==null?names.clone():explicit.clone();if(explicit==null)values[0]="";
        int selected=Math.max(0,Arrays.asList(values).indexOf(filters.get(key)));
        TvUi.choices(activity,name,names,selected,(dialog,index)->{dialog.dismiss();if(names[index].equals("自定义…")){custom(name,key);return;}filters.set(key,values[index]);refresh(name);},null);
    }
    private void refresh(String name){build();for(int i=0;i<fields.getChildCount();i++){View row=fields.getChildAt(i);if(row instanceof LinearLayout)for(int j=0;j<((LinearLayout)row).getChildCount();j++){View child=((LinearLayout)row).getChildAt(j);if(child instanceof Button&&((Button)child).getText().toString().startsWith(name+"  ")){child.requestFocus();return;}}}}
    private void years(){ArrayList<String> labels=new ArrayList<>(Arrays.asList("全部","近三年")),values=new ArrayList<>(Arrays.asList("","3"));int year=Calendar.getInstance().get(Calendar.YEAR);for(int y=year;y>year-10;y--){labels.add(""+y);values.add(""+y);}Collections.addAll(labels,"20年代","10年代","00年代","90年代","80年代","70年代","60年代","更早","自定义…");Collections.addAll(values,"120","110","100","90","80","70","60","1","custom");options("年代","year",labels.toArray(new String[0]),values.toArray(new String[0]));}
    private void genres(boolean exclude){
        String name=exclude?"排除类型":"类型";Set<String> selection=exclude?filters.excluded:filters.genres;String[] names=category.equals("/ac")?ANIME_GENRES:MOVIE_GENRES;
        AlertDialog dialog=new AlertDialog.Builder(activity).setTitle(name).setPositiveButton("完成",(d,w)->refresh(name)).setNeutralButton("清空",(d,w)->{selection.clear();refresh(name);}).create();ScrollView scroll=new ScrollView(activity);LinearLayout all=TvUi.column(activity);TvUi.pad(all,16);scroll.addView(all);LinearLayout row=null;Button first=null;
        for(int i=0;i<names.length;i++){String genre=names[i];if(i%4==0){row=TvUi.row(activity);row.setGravity(Gravity.TOP);all.addView(row);}Button b=TvUi.button(activity,genre,()->{});b.setSelected(selection.contains(genre));b.setOnClickListener(v->{filters.toggleGenre(genre,exclude);b.setSelected(selection.contains(genre));});LayoutParams lp=new LayoutParams(0,d(46),1);lp.setMargins(d(3),d(3),d(3),d(5));row.addView(b,lp);if(first==null)first=b;}
        if(names.length%4!=0)for(int i=names.length%4;i<4;i++)row.addView(new View(activity),new LayoutParams(0,1,1));dialog.setView(scroll);dialog.show();TvUi.styleDialog(activity,dialog);scroll.getLayoutParams().height=d(300);scroll.requestLayout();Button focus=first;scroll.post(focus::requestFocus);dialog.setOnDismissListener(d->refresh(name));
    }
    private void scores(){String[] names={"不限","6 分以上","7 分以上","8 分以上","9 分以上","自定义区间…"};String[] values={"","6_10","7_10","8_10","9_10"};TvUi.choices(activity,"评分区间",names,Math.max(0,Arrays.asList(values).indexOf(filters.get("rrange"))),(dialog,index)->{dialog.dismiss();if(index<values.length){filters.set("rrange",values[index]);refresh("评分");}else scoreRange();},null);}
    private void scoreRange(){
        LinearLayout row=TvUi.row(activity);TvUi.pad(row,24);EditText min=number("最低分",0),max=number("最高分",10);row.addView(min,new LayoutParams(0,d(54),1));row.addView(max,new LayoutParams(0,d(54),1));
        AlertDialog dialog=new AlertDialog.Builder(activity).setTitle("评分 0–10").setView(row).setPositiveButton("确定",null).setNegativeButton("返回",null).create();dialog.show();TvUi.styleDialog(activity,dialog);dialog.getButton(-1).setOnClickListener(v->{try{double low=Double.parseDouble(min.getText().toString()),high=Double.parseDouble(max.getText().toString());if(low<0||high>10||low>high)throw new NumberFormatException();filters.set("rrange",String.format(Locale.US,"%.1f_%.1f",low,high));dialog.dismiss();refresh("评分");}catch(Exception e){min.setError("请填写 0–10，最低分不高于最高分");}});
    }
    private EditText number(String hint,int initial){EditText input=new EditText(activity);input.setSingleLine(true);input.setTextSize(20);input.setTextColor(TvUi.TEXT);input.setHint(hint);input.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);input.setText(""+initial);input.setSelectAllOnFocus(true);return input;}
    private void time(){String[] names={"添加时间","更新时间",category.equals("/mv")?"上映时间":"首播时间"},values={"","uptime","date"};TvUi.choices(activity,"按哪种时间筛选",names,Math.max(0,Arrays.asList(values).indexOf(filters.get("timetype"))),(dialog,index)->{dialog.dismiss();filters.set("timetype",values[index]);options("时间","trange",new String[]{"不限","7 天内","30 天内","90 天内","120 天内","自定义…"},new String[]{"","7","30","90","120","custom"});},null);}
    private void custom(String name,String key){
        EditText input=new EditText(activity);input.setSingleLine(true);input.setTextSize(20);input.setText(filters.get(key));input.setSelectAllOnFocus(true);boolean numeric=Arrays.asList("year","srange","trange").contains(key);if(numeric)input.setInputType(InputType.TYPE_CLASS_NUMBER);LinearLayout form=TvUi.column(activity);TvUi.pad(form,24);form.addView(input);
        AlertDialog dialog=new AlertDialog.Builder(activity).setTitle(name).setView(form).setPositiveButton("确定",null).setNegativeButton("返回",null).create();dialog.show();TvUi.styleDialog(activity,dialog);dialog.getButton(-1).setOnClickListener(v->{String value=input.getText().toString().trim();if(numeric&&!value.isEmpty()){try{int n=Integer.parseInt(value);if(n<1||(key.equals("trange")&&n>120)||(key.equals("srange")&&n>1000000))throw new NumberFormatException();}catch(Exception e){input.setError(key.equals("trange")?"请输入 1–120 天":"请输入有效数字");return;}}filters.set(key,value);dialog.dismiss();refresh(name);});
    }
}
