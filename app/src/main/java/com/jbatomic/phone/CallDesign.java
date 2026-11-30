package com.jbatomic.phone;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.function.IntConsumer;

/** Native, theme-aware call controls and bottom sheets. */
final class CallDesign {
    private CallDesign(){}
    static final int SIM=0, DEFAULT_LINE=1, EAR=2, SPEAKER=3, BLUETOOTH=4, HEADSET=5, MIC=6, MUTED_MIC=7, KEYPAD=8, HOLD=9, RESUME=10, PERSON=11, END=12, ANSWER=13, RECORD=14, WIZARD=15, PALETTE=16, SLIDERS=17, BACK=18, BELL=19, LOCK=20, SHIELD=21, SQUARE=22, HEIGHT=23, TEXT_SIZE=24, HOME=25, RESET=26, CHECK=27, MUSIC=28, PLUS=29, TRASH=30, STOP=31, INFO=32, SEARCH=33, INCOMING=34, OUTGOING=35, MISSED=36, MESSAGE=37, CHEVRON=38;
    static String t(String f,String e){return Ui.t(f,e);}
    static View icon(Activity a,int type,int color){
        return new View(a){
            final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            void line(Canvas c,float x,float y,float x2,float y2){c.drawLine(x,y,x2,y2,p);}
            @Override protected void onDraw(Canvas c){
                super.onDraw(c);c.save();float scale=Math.min(getWidth(),getHeight())/24f;c.translate((getWidth()-24*scale)/2,(getHeight()-24*scale)/2);c.scale(scale,scale);
                p.setColor(color);p.setStrokeWidth(1.8f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStyle(Paint.Style.STROKE);
                switch(type){
                    case SIM:{Path q=new Path();q.moveTo(6,2);q.lineTo(14,2);q.lineTo(19,7);q.lineTo(19,22);q.lineTo(5,22);q.lineTo(5,3);q.close();c.drawPath(q,p);c.drawRoundRect(8,11,16,19,1,1,p);line(c,12,11,12,19);line(c,8,15,16,15);break;}
                    case DEFAULT_LINE:c.drawRoundRect(6,2,18,22,3,3,p);line(c,10,19,14,19);break;
                    case EAR:case ANSWER:case END:{
                        if(type==END)c.rotate(135,12,12);
                        Path q=new Path();q.moveTo(5,3);q.lineTo(9,3);q.lineTo(11,8);q.lineTo(8,10);q.quadTo(10,15,14,16);q.lineTo(17,13);q.lineTo(21,15);q.lineTo(21,19);q.quadTo(20,22,16,21);q.quadTo(5,18,3,7);q.quadTo(3,3,5,3);q.close();c.drawPath(q,p);break;}
                    case SPEAKER:{Path q=new Path();q.moveTo(3,9);q.lineTo(7,9);q.lineTo(13,4);q.lineTo(13,20);q.lineTo(7,15);q.lineTo(3,15);q.close();c.drawPath(q,p);c.drawArc(10,6,20,18,-48,96,false,p);c.drawArc(10,2,24,22,-45,90,false,p);break;}
                    case BLUETOOTH:line(c,12,2,12,22);line(c,12,2,18,7);line(c,18,7,6,17);line(c,6,7,18,17);line(c,18,17,12,22);break;
                    case HEADSET:c.drawArc(3,3,21,21,180,180,false,p);c.drawRoundRect(3,11,7,20,2,2,p);c.drawRoundRect(17,11,21,20,2,2,p);break;
                    case MIC:case MUTED_MIC:c.drawRoundRect(9,2,15,14,3,3,p);c.drawArc(5,4,19,19,0,180,false,p);line(c,12,19,12,22);line(c,9,22,15,22);if(type==MUTED_MIC)line(c,3,3,21,21);break;
                    case KEYPAD:p.setStyle(Paint.Style.FILL);for(int y=0;y<3;y++)for(int x=0;x<3;x++)c.drawCircle(6+x*6,6+y*6,1.6f,p);break;
                    case HOLD:line(c,9,5,9,19);line(c,15,5,15,19);break;
                    case RESUME:{Path q=new Path();q.moveTo(8,4);q.lineTo(20,12);q.lineTo(8,20);q.close();c.drawPath(q,p);break;}
                    case PERSON:c.drawCircle(12,7,4,p);c.drawRoundRect(4,14,20,22,5,5,p);break;
                    case RECORD:c.drawCircle(12,12,9,p);p.setStyle(Paint.Style.FILL);c.drawCircle(12,12,4,p);break;
                    case WIZARD:line(c,4,20,17,7);line(c,7,21,20,8);line(c,17,2,17,5);line(c,15,3.5f,19,3.5f);line(c,5,4,5,9);line(c,2.5f,6.5f,7.5f,6.5f);break;
                    case PALETTE:{Path q=new Path();q.moveTo(12,3);q.cubicTo(1,3,1,21,12,21);q.cubicTo(17,21,12,15,17,15);q.cubicTo(25,15,23,3,12,3);c.drawPath(q,p);p.setStyle(Paint.Style.FILL);c.drawCircle(7,9,1.3f,p);c.drawCircle(12,6.5f,1.3f,p);c.drawCircle(17,9,1.3f,p);break;}
                    case SLIDERS:for(int i=0;i<3;i++){float y=5+i*7;float x=i==1?16:8;line(c,3,y,x-3,y);line(c,x+3,y,21,y);c.drawCircle(x,y,3,p);}break;
                    case BACK:line(c,20,12,4,12);line(c,4,12,11,5);line(c,4,12,11,19);break;
                    case BELL:{Path q=new Path();q.moveTo(4,17);q.lineTo(6,14);q.lineTo(6,9);q.cubicTo(6,2,18,2,18,9);q.lineTo(18,14);q.lineTo(20,17);q.close();c.drawPath(q,p);c.drawArc(9,17,15,22,0,180,false,p);break;}
                    case LOCK:c.drawRoundRect(5,10,19,21,2,2,p);c.drawArc(8,3,16,13,180,180,false,p);line(c,8,8,8,10);line(c,16,8,16,10);line(c,12,14,12,17);break;
                    case SHIELD:{Path q=new Path();q.moveTo(12,2);q.lineTo(21,6);q.lineTo(20,14);q.quadTo(18,19,12,22);q.quadTo(6,19,4,14);q.lineTo(3,6);q.close();c.drawPath(q,p);line(c,8,12,11,15);line(c,11,15,16,9);break;}
                    case SQUARE:c.drawRoundRect(4,4,20,20,4,4,p);break;
                    case HEIGHT:line(c,12,3,12,21);line(c,8,7,12,3);line(c,16,7,12,3);line(c,8,17,12,21);line(c,16,17,12,21);break;
                    case TEXT_SIZE:line(c,3,5,21,5);line(c,12,5,12,20);line(c,8,20,16,20);break;
                    case HOME:{Path q=new Path();q.moveTo(3,11);q.lineTo(12,3);q.lineTo(21,11);q.lineTo(19,11);q.lineTo(19,21);q.lineTo(5,21);q.lineTo(5,11);q.close();c.drawPath(q,p);c.drawRect(10,15,14,21,p);break;}
                    case RESET:c.drawArc(4,4,20,20,-90,300,false,p);line(c,12,4,7,4);line(c,7,4,10,9);break;
                    case CHECK:line(c,5,12,10,17);line(c,10,17,19,7);break;
                    case MUSIC:line(c,10,17,10,5);line(c,10,5,20,3);line(c,20,3,20,15);c.drawOval(3,15,10,21,p);c.drawOval(13,13,20,19,p);break;
                    case PLUS:line(c,12,4,12,20);line(c,4,12,20,12);break;
                    case TRASH:line(c,4,6,20,6);c.drawRoundRect(6,6,18,21,2,2,p);line(c,9,3,15,3);line(c,10,10,10,17);line(c,14,10,14,17);break;
                    case STOP:c.drawRoundRect(5,5,19,19,2,2,p);break;
                    case INFO:c.drawCircle(12,12,9,p);line(c,12,11,12,17);p.setStyle(Paint.Style.FILL);c.drawCircle(12,7,1,p);break;
                    case SEARCH:c.drawCircle(10,10,6,p);line(c,14.5f,14.5f,21,21);break;
                    case INCOMING:line(c,19,5,5,19);line(c,5,10,5,19);line(c,5,19,14,19);break;
                    case OUTGOING:line(c,5,19,19,5);line(c,10,5,19,5);line(c,19,5,19,14);break;
                    case MISSED:line(c,3,7,9,13);line(c,9,13,16,6);line(c,10,6,16,6);line(c,16,6,16,12);line(c,17,16,22,21);line(c,22,16,17,21);break;
                    case MESSAGE:{Path q=new Path();q.moveTo(4,4);q.lineTo(20,4);q.lineTo(20,17);q.lineTo(10,17);q.lineTo(4,21);q.close();c.drawPath(q,p);line(c,8,9,16,9);line(c,8,13,13,13);break;}
                    case CHEVRON:line(c,9,5,16,12);line(c,16,12,9,19);break;
                    default:break;
                }c.restore();
            }
        };
    }
    static void tile(Activity a,LinearLayout row,int symbol,String label,boolean active,boolean enabled,Runnable click){
        int bg=active?Ui.mix(Ui.PANEL,Ui.BLUE):Ui.PANEL,fg=Ui.foreground(bg);
        LinearLayout tile=Ui.column(a);tile.setGravity(Gravity.CENTER);tile.setPadding(Ui.dp(a,4),Ui.dp(a,8),Ui.dp(a,4),Ui.dp(a,8));
        GradientDrawable shape=Ui.shape(a,bg,Ui.rounding);if(active)shape.setStroke(Ui.dp(a,1),Ui.BLUE);
        tile.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),shape,null));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(Ui.dp(a,4),Ui.dp(a,4),Ui.dp(a,4),Ui.dp(a,4));row.addView(tile,lp);tile.setMinimumHeight(Ui.dp(a,76));
        View i=icon(a,symbol,fg);tile.addView(i,new LinearLayout.LayoutParams(Ui.dp(a,26),Ui.dp(a,26)));Ui.gap(a,tile,4);
        TextView name=Ui.text(a,label,12,fg,true);Ui.center(name);tile.addView(name);
        tile.setContentDescription(label);tile.setEnabled(enabled);tile.setFocusable(enabled);tile.setAlpha(enabled?1f:.45f);if(enabled)tile.setOnClickListener(v->click.run());
    }
    static void primary(Activity a,LinearLayout parent,int symbol,String label,int bg,Runnable action){
        LinearLayout row=Ui.row(a);row.setGravity(Gravity.CENTER);row.setPadding(Ui.dp(a,12),Ui.dp(a,12),Ui.dp(a,12),Ui.dp(a,12));int fg=Ui.foreground(bg);
        Ui.surface(a,row,bg,Math.max(24,Ui.rounding));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(Ui.dp(a,4),Ui.dp(a,4),Ui.dp(a,4),Ui.dp(a,4));parent.addView(row,lp);row.setMinimumHeight(Ui.dp(a,56));
        row.addView(icon(a,symbol,fg),new LinearLayout.LayoutParams(Ui.dp(a,24),Ui.dp(a,24)));TextView name=Ui.text(a,label,16,fg,true);name.setPadding(Ui.dp(a,10),0,0,0);row.addView(name);row.setContentDescription(label);row.setFocusable(true);row.setOnClickListener(v->action.run());
    }
    static final class Choice{
        final int symbol;final String title,subtitle;
        Choice(int symbol,String title,String subtitle){this.symbol=symbol;this.title=title;this.subtitle=subtitle;}
    }
    static final class Sheet{
        final Dialog dialog;final LinearLayout body;
        Sheet(Activity a,String title,String subtitle){
            dialog=new Dialog(a);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            LinearLayout panel=Ui.column(a);int pad=Ui.dp(a,16);
            GradientDrawable bg=Ui.shape(a,Ui.BG,0);float radius=Ui.dp(a,28);bg.setCornerRadii(new float[]{radius,radius,radius,radius,0,0,0,0});panel.setBackground(bg);panel.setPadding(pad,Ui.dp(a,12),pad,pad);
            View handle=new View(a);handle.setBackground(Ui.shape(a,Ui.MUTED,4));LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(Ui.dp(a,36),Ui.dp(a,4));hp.gravity=Gravity.CENTER;panel.addView(handle,hp);Ui.gap(a,panel,12);
            LinearLayout heading=Ui.row(a);panel.addView(heading);TextView text=Ui.text(a,title,21,Ui.TEXT,true);heading.addView(text,new LinearLayout.LayoutParams(0,-2,1));TextView close=Ui.text(a,"×",26,Ui.foreground(Ui.PANEL),false);Ui.center(close);Ui.surface(a,close,Ui.PANEL,22);heading.addView(close,new LinearLayout.LayoutParams(Ui.dp(a,44),Ui.dp(a,44)));close.setContentDescription(t("Fermer","Close"));close.setFocusable(true);close.setOnClickListener(v->dialog.dismiss());
            Ui.caption(a,panel,subtitle);Ui.gap(a,panel,8);
            ScrollView scroll=new ScrollView(a);scroll.setFillViewport(false);panel.addView(scroll,new LinearLayout.LayoutParams(-1,-2,1));body=Ui.column(a);scroll.addView(body,new ScrollView.LayoutParams(-1,-2));
            panel.setOnApplyWindowInsetsListener((v,insets)->{
                int bottom;
                if(android.os.Build.VERSION.SDK_INT>=30)bottom=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()).bottom;
                else bottom=insets.getSystemWindowInsetBottom();
                panel.setPadding(pad,Ui.dp(a,12),pad,pad+bottom);
                return insets;
            });
            dialog.setContentView(panel);dialog.setCanceledOnTouchOutside(true);
            Window w=dialog.getWindow();if(w!=null){w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setGravity(Gravity.BOTTOM);w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(.40f);w.setNavigationBarColor(Ui.BG);}
        }
        void show(Activity a){dialog.show();Window w=dialog.getWindow();if(w!=null){int max=(int)(a.getResources().getDisplayMetrics().heightPixels*.82f);View content=w.findViewById(android.R.id.content);if(content!=null){content.measure(View.MeasureSpec.makeMeasureSpec(a.getResources().getDisplayMetrics().widthPixels,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));w.setLayout(-1,Math.min(max,content.getMeasuredHeight()));}else w.setLayout(-1,-2);}}
    }
    static Dialog choices(Activity a,String title,String subtitle,Choice[] options,int selected,IntConsumer action){
        Sheet s=new Sheet(a,title,subtitle);
        for(int i=0;i<options.length;i++){final int index=i;Choice o=options[i];boolean active=i==selected;
            int bg=active?Ui.mix(Ui.PANEL,Ui.BLUE):Ui.PANEL,fg=Ui.foreground(bg);
            LinearLayout row=Ui.row(a);row.setPadding(Ui.dp(a,12),Ui.dp(a,10),Ui.dp(a,12),Ui.dp(a,10));row.setMinimumHeight(Ui.dp(a,72));
            GradientDrawable d=Ui.shape(a,bg,Ui.rounding);if(active)d.setStroke(Ui.dp(a,2),Ui.BLUE);row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),d,null));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=Ui.dp(a,8);s.body.addView(row,lp);
            View symbol=icon(a,o.symbol,fg);row.addView(symbol,new LinearLayout.LayoutParams(Ui.dp(a,32),Ui.dp(a,32)));LinearLayout text=Ui.column(a);text.setPadding(Ui.dp(a,12),0,Ui.dp(a,8),0);row.addView(text,new LinearLayout.LayoutParams(0,-2,1));text.addView(Ui.text(a,o.title,16,fg,true));text.addView(Ui.text(a,o.subtitle,12,fg,false));
            RadioButton radio=new RadioButton(a);radio.setButtonTintList(ColorStateList.valueOf(active?Ui.BLUE:fg));radio.setChecked(active);radio.setClickable(false);radio.setFocusable(false);radio.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);row.addView(radio,new LinearLayout.LayoutParams(-2,-2));
            row.setContentDescription(o.title+", "+o.subtitle+(active?", "+t("sélectionné","selected"):""));row.setFocusable(true);row.setSelected(active);row.setOnClickListener(v->{s.dialog.dismiss();action.accept(index);});
        }
        s.show(a);return s.dialog;
    }
}
