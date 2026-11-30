package com.jbatomic.phone;
import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.*;
import android.widget.*;
final class Ui {
    static final int BG=0xff0c1422,PANEL=0xff17263a,BLUE=0xff38bdf8,TEXT=0xfff5faff,MUTED=0xffa6b8cf,GREEN=0xff22c88b,RED=0xffea5262;
    static boolean fr(){return java.util.Locale.getDefault().getLanguage().equals("fr");}
    static String t(String f,String e){return fr()?f:e;}
    static int dp(Activity a,int n){return Math.round(n*a.getResources().getDisplayMetrics().density);}
    static LinearLayout column(Activity a){LinearLayout l=new LinearLayout(a);l.setOrientation(LinearLayout.VERTICAL);return l;}
    static LinearLayout row(Activity a){LinearLayout l=new LinearLayout(a);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    static GradientDrawable shape(Activity a,int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(a,radius));return d;}
    static void surface(Activity a,View v,int color,int radius){v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x30ffffff),shape(a,color,radius),null));}
    static LinearLayout frame(Activity a){
        LinearLayout l=column(a);l.setBackgroundColor(BG);
        l.setOnApplyWindowInsetsListener((v,i)->{
            if(android.os.Build.VERSION.SDK_INT>=30){android.graphics.Insets b=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());v.setPadding(b.left,b.top,b.right,b.bottom);}
            else v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
            return i;
        });
        a.setContentView(l);l.requestApplyInsets();return l;
    }
    static LinearLayout content(Activity a,LinearLayout frame){
        ScrollView scroll=new ScrollView(a);scroll.setFillViewport(true);
        frame.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout l=column(a);int p=dp(a,16);l.setPadding(p,dp(a,8),p,p);scroll.addView(l,new ScrollView.LayoutParams(-1,-2));return l;
    }
    static LinearLayout root(Activity a){return content(a,frame(a));}
    static TextView text(Activity a,String s,int size,int color,boolean bold){TextView v=new TextView(a);v.setText(s);v.setTextSize(size);v.setTextColor(color);if(bold)v.setTypeface(null,Typeface.BOLD);return v;}
    static TextView label(Activity a,LinearLayout p,String s,int size){TextView v=text(a,s,size,TEXT,false);v.setPadding(0,dp(a,5),0,dp(a,5));p.addView(v);return v;}
    static void caption(Activity a,LinearLayout p,String s){TextView v=label(a,p,s,13);v.setTextColor(MUTED);}
    static void title(Activity a,LinearLayout p,String s){TextView v=text(a,s,25,TEXT,true);v.setPadding(0,dp(a,6),0,dp(a,10));p.addView(v);}
    static void center(TextView v){v.setGravity(Gravity.CENTER);}
    static void gap(Activity a,LinearLayout p,int h){View v=new View(a);p.addView(v,new LinearLayout.LayoutParams(1,dp(a,h)));}
    static LinearLayout card(Activity a,LinearLayout p){LinearLayout l=column(a);l.setBackground(shape(a,PANEL,20));int d=dp(a,14);l.setPadding(d,d,d,d);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(a,10);p.addView(l,lp);return l;}
    static Button button(Activity a,LinearLayout p,String s,Runnable f){return action(a,p,s,PANEL,TEXT,f);}
    static Button action(Activity a,LinearLayout p,String s,int bg,int fg,Runnable f){Button b=new Button(a);b.setText(s);b.setTextSize(14);b.setAllCaps(false);b.setTextColor(fg);b.setMinHeight(dp(a,48));b.setMinimumHeight(dp(a,48));b.setPadding(dp(a,8),dp(a,7),dp(a,8),dp(a,7));b.setStateListAnimator(null);surface(a,b,bg,18);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(dp(a,3),dp(a,4),dp(a,3),dp(a,4));p.addView(b,lp);b.setOnClickListener(v->f.run());return b;}
    static void weight(Button b){LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)b.getLayoutParams();lp.width=0;lp.weight=1;b.setLayoutParams(lp);}
    static LinearLayout key(Activity a,LinearLayout p,String digit,String letters,Runnable f){LinearLayout box=column(a);box.setGravity(Gravity.CENTER);surface(a,box,PANEL,28);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(a,56),1);lp.setMargins(dp(a,5),dp(a,4),dp(a,5),dp(a,4));p.addView(box,lp);TextView n=text(a,digit,26,TEXT,true);center(n);box.addView(n);TextView small=text(a,letters.isEmpty()?" ":letters,10,MUTED,false);center(small);box.addView(small);box.setContentDescription(digit);box.setFocusable(true);box.setOnClickListener(v->f.run());return box;}
    static View navIcon(Activity a,int index,int color){
        return new View(a){
            final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(android.graphics.Canvas c){
                super.onDraw(c);c.save();c.scale(getWidth()/24f,getHeight()/24f);
                paint.setColor(color);paint.setStrokeWidth(1.8f);paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);paint.setStrokeJoin(android.graphics.Paint.Join.ROUND);paint.setStyle(android.graphics.Paint.Style.STROKE);
                if(index==0){paint.setStyle(android.graphics.Paint.Style.FILL);for(int y=0;y<3;y++)for(int x=0;x<3;x++)c.drawCircle(6+x*6,6+y*6,1.7f,paint);}
                else if(index==1){c.drawCircle(12,12,9,paint);c.drawLine(12,7,12,12,paint);c.drawLine(12,12,16,14,paint);}
                else if(index==2){c.drawCircle(12,7,3.5f,paint);c.drawRoundRect(4,13,20,21,4,4,paint);}
                else if(index==3){android.graphics.Path q=new android.graphics.Path();q.moveTo(12,2);q.lineTo(21,6);q.lineTo(20,13);q.quadTo(18,19,12,22);q.quadTo(6,19,4,13);q.lineTo(3,6);q.close();c.drawPath(q,paint);c.drawLine(8,12,11,15,paint);c.drawLine(11,15,16,9,paint);}
                else{c.drawCircle(12,12,6,paint);c.drawCircle(12,12,2,paint);for(int i=0;i<8;i++){double v=i*Math.PI/4;c.drawLine(12+(float)Math.cos(v)*6.5f,12+(float)Math.sin(v)*6.5f,12+(float)Math.cos(v)*9.5f,12+(float)Math.sin(v)*9.5f,paint);}}
                c.restore();
            }
        };
    }
    static void toast(Activity a,String s){Toast.makeText(a,s,Toast.LENGTH_LONG).show();}
}