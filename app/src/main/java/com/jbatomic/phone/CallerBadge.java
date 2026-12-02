package com.jbatomic.phone;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.telecom.Call;
import android.telecom.TelecomManager;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Collections;
import java.util.Set;

final class CallerBadge {
    static String t(String f,String e){return Ui.t(f,e);}
    static SharedPreferences reports(Context c){return c.getSharedPreferences("caller_reports",0);}
    static CallerReputation.Kind kind(Context c,String raw){
        SharedPreferences p=c.getSharedPreferences("shield",0);
        Set<String> empty=Collections.emptySet();
        return CallerReputation.classify(raw,Advanced.lookup(c,raw)!=null,p.getStringSet("trusted",empty),p.getStringSet("blocked",empty),p.getStringSet("custom_prefixes",empty),reports(c).getString(ShieldRules.normalize(raw),""));
    }
    static String raw(Call c){
        if(c==null||c.getDetails().getHandlePresentation()!=TelecomManager.PRESENTATION_ALLOWED)return "";
        Uri u=c.getDetails().getHandle();
        return u!=null&&"tel".equals(u.getScheme())?u.getSchemeSpecificPart():"";
    }
    static String label(CallerReputation.Kind k){
        switch(k){
            case PUBLIC:return t("Numéro public répertorié","Listed public number");
            case TRUSTED:return t("Liste blanche personnelle","Personal allow list");
            case BLOCKED:return t("Liste noire personnelle","Personal block list");
            case MARKETING_PREFIX:return t("Démarchage possible","Possible telemarketing");
            case CUSTOM_PREFIX:return t("Préfixe suspect","Suspect prefix");
            case REPORTED_SPAM:return t("Spam signalé","Reported spam");
            case REPORTED_MARKETING:return t("Démarchage signalé","Reported telemarketing");
            case REPORTED_SCAM:return t("Arnaque suspectée","Suspected scam");
            default:return "";
        }
    }
    static String detail(CallerReputation.Kind k){
        switch(k){
            case PUBLIC:return t("Annuaire local • identité non garantie","Local directory • identity not verified");
            case TRUSTED:return t("Exception personnelle • identité non garantie","Personal exception • identity not verified");
            case BLOCKED:return t("Ajouté à votre liste noire","Added to your block list");
            case MARKETING_PREFIX:return t("Préfixe de numérotation automatisée • pas une preuve de fraude","Automated numbering prefix • not proof of fraud");
            case CUSTOM_PREFIX:return t("Correspond à une règle personnalisée","Matches a custom rule");
            case REPORTED_SPAM:case REPORTED_MARKETING:case REPORTED_SCAM:return t("Votre signalement local • non vérifié","Your local report • unverified");
            default:return "";
        }
    }
    static int color(CallerReputation.Kind k){
        switch(k){
            case PUBLIC:case TRUSTED:return 0xff16704a;
            case BLOCKED:case REPORTED_SCAM:case REPORTED_SPAM:return 0xffa82035;
            default:return 0xff82521a;
        }
    }
    static String notification(Context c,Call call){
        CallerReputation.Kind k=kind(c,raw(call));
        if(k==CallerReputation.Kind.PUBLIC||k==CallerReputation.Kind.NONE)return "";
        return label(k)+(k==CallerReputation.Kind.REPORTED_SCAM||k==CallerReputation.Kind.REPORTED_MARKETING||k==CallerReputation.Kind.REPORTED_SPAM?t(" (local)"," (local)"):"");
    }
    static void render(Activity a,LinearLayout root,String raw){
        CallerReputation.Kind k=kind(a,raw);
        if(k==CallerReputation.Kind.NONE)return;
        LinearLayout row=Ui.row(a);int bg=color(k);
        row.setBackground(Ui.shape(a,bg,14));row.setPadding(Ui.dp(a,12),Ui.dp(a,9),Ui.dp(a,12),Ui.dp(a,9));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,Ui.dp(a,6),0,Ui.dp(a,6));root.addView(row,lp);
        row.addView(CallDesign.icon(a,CallDesign.SHIELD,0xffffffff),new LinearLayout.LayoutParams(Ui.dp(a,24),Ui.dp(a,24)));
        LinearLayout text=Ui.column(a);text.setPadding(Ui.dp(a,9),0,0,0);row.addView(text,new LinearLayout.LayoutParams(0,-2,1));
        text.addView(Ui.text(a,label(k),15,0xffffffff,true));text.addView(Ui.text(a,detail(k),12,0xffffffff,false));
    }
    static boolean reportable(String raw){return ShieldRules.normalize(raw).length()>=7&&PublicNumbers.lookup(raw)==null;}
    static void report(Activity a,String raw,Runnable changed){
        if(!reportable(raw)){Ui.toast(a,t("Ce numéro ne peut pas être signalé","This number cannot be reported"));return;}
        String n=ShieldRules.normalize(raw);
        String[] keys={"marketing","scam","spam",""};
        String[] labels={t("Démarchage","Telemarketing"),t("Arnaque suspectée","Suspected scam"),t("Spam / appel indésirable","Spam / unwanted call"),t("Effacer le signalement","Clear report")};
        new AlertDialog.Builder(a).setTitle(t("Signalement personnel","Personal report"))
            .setItems(labels,(d,w)->{
                SharedPreferences.Editor edit=reports(a).edit();
                if(keys[w].isEmpty())edit.remove(n);else edit.putString(n,keys[w]);
                edit.apply();
                Ui.toast(a,t("Signalement local mis à jour • aucun blocage ajouté","Local report updated • no block added"));
                if(changed!=null)changed.run();
                if(!keys[w].isEmpty())RangeSettings.suggest(a,n,changed);
            }).setNegativeButton(t("Annuler","Cancel"),null).show();
    }
}
