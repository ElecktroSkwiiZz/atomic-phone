package com.jbatomic.phone;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.WindowInsets;
import android.widget.*;
final class Ui {
    static final int BG=0xff101b2d, PANEL=0xff20334b, BLUE=0xff38bdf8, TEXT=0xfff5faff;
    static boolean fr(){return java.util.Locale.getDefault().getLanguage().equals("fr");}
    static String t(String fr,String en){return fr()?fr:en;}
    static int dp(Activity a,int n){return Math.round(n*a.getResources().getDisplayMetrics().density);}
    static LinearLayout root(Activity a){
        LinearLayout root=new LinearLayout(a); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(BG);
        int p=dp(a,16); root.setPadding(p,p,p,p);
        root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets b=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(p+b.left,p+b.top,p+b.right,p+b.bottom);return i;});
        // The Type-based API is only available from API 30.
        if(android.os.Build.VERSION.SDK_INT<30) root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(p+i.getSystemWindowInsetLeft(),p+i.getSystemWindowInsetTop(),p+i.getSystemWindowInsetRight(),p+i.getSystemWindowInsetBottom());return i;});
        ScrollView scroll=new ScrollView(a);scroll.setFillViewport(true);scroll.addView(root);a.setContentView(scroll);root.requestApplyInsets();return root;
    }
    static TextView label(Activity a,LinearLayout p,String s,int size){TextView v=new TextView(a);v.setText(s);v.setTextSize(size);v.setTextColor(TEXT);v.setPadding(0,dp(a,8),0,dp(a,8));p.addView(v);return v;}
    static Button button(Activity a,LinearLayout p,String s,Runnable f){Button b=new Button(a);b.setText(s);b.setAllCaps(false);b.setTextColor(TEXT);GradientDrawable d=new GradientDrawable();d.setColor(PANEL);d.setCornerRadius(dp(a,14));b.setBackground(d);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(a,49));lp.setMargins(dp(a,3),dp(a,4),dp(a,3),dp(a,4));p.addView(b,lp);b.setOnClickListener(v->f.run());return b;}
    static void title(Activity a,LinearLayout p,String s){TextView v=label(a,p,s,27);v.setTypeface(null,Typeface.BOLD);v.setTextColor(BLUE);}
    static void toast(Activity a,String s){Toast.makeText(a,s,Toast.LENGTH_LONG).show();}
}