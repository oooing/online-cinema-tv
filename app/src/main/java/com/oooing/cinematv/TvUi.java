package com.oooing.cinematv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.*;
import android.widget.*;

final class TvUi {
    static final int BG=Color.rgb(14,20,27),PANEL=Color.rgb(26,35,45),TEXT=Color.rgb(240,244,244),MUTED=Color.rgb(158,174,185),ACCENT=Color.rgb(193,237,139);
    static int dp(Context c,float v){return Math.round(v*c.getResources().getDisplayMetrics().density);}
    static void immersive(Activity a){a.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_STABLE);}
    static GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(radius);return d;}
    static StateListDrawable focus(Context c,boolean filled){
        int radius=dp(c,filled?9:12);StateListDrawable d=new StateListDrawable();GradientDrawable focused=shape(filled?ACCENT:PANEL,radius);focused.setStroke(dp(c,3),ACCENT);
        GradientDrawable selected=shape(Color.rgb(39,54,44),radius);selected.setStroke(dp(c,1),ACCENT);
        GradientDrawable pressed=shape(filled?0xFF9DCC70:0xFF27362C,radius);if(!filled)pressed.setStroke(dp(c,3),ACCENT);
        d.addState(new int[]{-android.R.attr.state_enabled},shape(0xFF171D24,radius));d.addState(new int[]{android.R.attr.state_pressed},pressed);d.addState(new int[]{android.R.attr.state_focused},focused);d.addState(new int[]{android.R.attr.state_selected},selected);d.addState(new int[]{},shape(PANEL,radius));return d;
    }
    static TextView text(Context c,String value,int size,int color){TextView t=new TextView(c);t.setText(value);t.setTextSize(size);t.setTextColor(color);t.setIncludeFontPadding(false);return t;}
    static Button button(Context c,String label,Runnable action){
        Button b=new Button(c);b.setId(View.generateViewId());b.setStateListAnimator(null);b.setText(label);b.setTextSize(18);b.setAllCaps(false);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setMinimumHeight(0);b.setMinHeight(0);b.setMinimumWidth(0);b.setMinWidth(0);b.setSingleLine(true);b.setEllipsize(android.text.TextUtils.TruncateAt.END);
        b.setPadding(dp(c,16),dp(c,8),dp(c,16),dp(c,8));b.setBackground(focus(c,true));
        b.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{android.R.attr.state_pressed},new int[]{android.R.attr.state_focused},new int[]{android.R.attr.state_selected},new int[]{}},new int[]{MUTED,BG,BG,ACCENT,TEXT}));
        b.setOnClickListener(v->action.run());return b;
    }
    static LinearLayout column(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.VERTICAL);return l;}
    static LinearLayout row(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.HORIZONTAL);l.setBaselineAligned(false);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    static void pad(View v,int n){int d=dp(v.getContext(),n);v.setPadding(d,d,d,d);}
    static LinearLayout.LayoutParams lp(Context c,int w,int h){return new LinearLayout.LayoutParams(w<0?w:dp(c,w),h<0?h:dp(c,h));}
    static ImageView poster(Context c){
        ImageView image=new ImageView(c){private final android.graphics.Paint edge=new android.graphics.Paint(3);
            @Override protected void onDraw(android.graphics.Canvas canvas){super.onDraw(canvas);edge.setColor(0x1AFFFFFF);edge.setStyle(android.graphics.Paint.Style.STROKE);edge.setStrokeWidth(1);canvas.drawRoundRect(1.5f,1.5f,getWidth()-1.5f,getHeight()-1.5f,dp(c,4),dp(c,4),edge);}};
        image.setBackground(shape(PANEL,dp(c,4)));image.setClipToOutline(true);image.setScaleType(ImageView.ScaleType.CENTER_CROP);return image;
    }
    static AlertDialog choices(Activity a,String heading,String[] labels,int selected,DialogInterface.OnClickListener action,Runnable dismissed){
        AlertDialog dialog=new AlertDialog.Builder(a).setTitle(heading).setNegativeButton("返回",null).create();
        ScrollView scroll=new ScrollView(a);LinearLayout list=column(a);list.setPadding(dp(a,20),dp(a,8),dp(a,20),dp(a,8));scroll.addView(list);
        Button initial=null;for(int i=0;i<labels.length;i++){final int index=i;Button b=button(a,labels[i],()->action.onClick(dialog,index));b.setGravity(Gravity.CENTER_VERTICAL|Gravity.LEFT);b.setSelected(i==selected);LinearLayout.LayoutParams row=lp(a,-1,48);row.bottomMargin=dp(a,6);list.addView(b,row);if(i==selected)initial=b;}
        dialog.setView(scroll);dialog.setOnDismissListener(d->{if(dismissed!=null)dismissed.run();});dialog.show();styleDialog(a,dialog);
        scroll.getLayoutParams().height=dp(a,Math.min(302,labels.length*54+16));scroll.requestLayout();Button focus=initial!=null?initial:(Button)list.getChildAt(0);if(focus!=null)scroll.post(focus::requestFocus);return dialog;
    }
    static void styleDialog(Activity a,AlertDialog dialog){
        android.view.Window window=dialog.getWindow();if(window!=null){window.setBackgroundDrawable(shape(PANEL,dp(a,16)));window.setLayout(dp(a,620),-2);window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);WindowManager.LayoutParams attrs=window.getAttributes();attrs.dimAmount=.7f;window.setAttributes(attrs);}
        TextView message=dialog.findViewById(android.R.id.message);if(message!=null){message.setTextSize(20);message.setTextColor(TEXT);}
        for(int id:new int[]{-1,-2,-3}){Button b=dialog.getButton(id);if(b!=null){b.setTextSize(18);b.setTextColor(new ColorStateList(new int[][]{new int[]{android.R.attr.state_focused},new int[]{}},new int[]{BG,TEXT}));b.setBackground(focus(a,true));}}
    }
    static String time(long ms){long sec=Math.max(0,ms/1000);return sec>=3600?String.format(java.util.Locale.US,"%d:%02d:%02d",sec/3600,sec/60%60,sec%60):String.format(java.util.Locale.US,"%02d:%02d",sec/60,sec%60);}
}
