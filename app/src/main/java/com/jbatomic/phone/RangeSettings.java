package com.jbatomic.phone;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import java.util.*;

final class RangeSettings {
    static String t(String f,String e){return Ui.t(f,e);}
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("shield",0);}
    static Set<String> ranges(Context c){return prefs(c).getStringSet("blocked_ranges",Collections.emptySet());}
    static String format(String n){return n.replaceAll("([0-9]{2})(?!$)","$1 ");}
    static void suggest(Activity a,String raw,Runnable changed){
        if(a.isFinishing()||a.isDestroyed())return;
        SharedPreferences p=prefs(a);
        if(!p.getBoolean("suggest_ranges",true))return;
        String n=ShieldRules.normalize(raw);
        Set<String> trusted=p.getStringSet("trusted",Collections.emptySet());
        Set<String> suspicious=new HashSet<>(p.getStringSet("blocked",Collections.emptySet()));
        for(Map.Entry<String,?> entry:CallerBadge.reports(a).getAll().entrySet())if(ShieldRanges.suspiciousReport(entry.getValue()))suspicious.add(entry.getKey());
        suspicious.removeIf(k->PublicNumbers.lookup(k)!=null);
        ShieldRanges candidate=ShieldRanges.suggest(n,suspicious,trusted,ranges(a));
        if(candidate!=null)confirm(a,candidate,true,changed);
    }
    static void edit(Activity a,Runnable changed){
        LinearLayout form=new LinearLayout(a);form.setOrientation(LinearLayout.VERTICAL);
        int pad=Ui.dp(a,20);form.setPadding(pad,0,pad,0);
        EditText first=new EditText(a),last=new EditText(a);
        for(EditText input:new EditText[]{first,last}){input.setSingleLine();input.setInputType(InputType.TYPE_CLASS_PHONE);form.addView(input,new LinearLayout.LayoutParams(-1,-2));}
        first.setHint(t("Premier numéro","First number"));last.setHint(t("Dernier numéro","Last number"));
        AlertDialog dialog=new AlertDialog.Builder(a).setTitle(t("Ajouter un intervalle","Add a range"))
            .setMessage(t("Deux numéros français à 10 chiffres, même préfixe de 4 chiffres, 1 000 numéros maximum. Les bornes sont incluses.","Two French 10-digit numbers, same first four digits, maximum 1,000 numbers. Both endpoints included."))
            .setView(form).setPositiveButton(t("Vérifier","Review"),null).setNegativeButton(t("Annuler","Cancel"),null).create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            ShieldRanges r=ShieldRanges.between(first.getText().toString(),last.getText().toString());
            if(r==null){last.setError(t("Intervalle invalide ou trop large","Invalid or oversized range"));return;}
            dialog.dismiss();confirm(a,r,false,changed);
        });
    }
    static void confirm(Activity a,ShieldRanges r,boolean automatic,Runnable changed){
        String message=(automatic?t("Deux numéros proches ont été signalés ou bloqués. Leur proximité ne prouve pas qu’ils appartiennent au même appelant.\n\n","Two nearby numbers were reported or blocked. Their proximity does not prove a common caller.\n\n"):"")
            +format(r.first)+" → "+format(r.last)+"\n"+r.size()+" "+t("numéros au total (bornes incluses).","numbers total (inclusive).")
            +"\n\n"+t("Refuser les appels de cet intervalle lorsque Shield est actif ? Les contacts connus, numéros fiables et services publics répertoriés sont exemptés de cette règle. Des appels légitimes peuvent néanmoins être concernés.","Reject calls within this interval when Shield is active? Known contacts, trusted numbers and listed public services bypass this rule. Legitimate calls may still be affected.");
        new AlertDialog.Builder(a).setTitle(automatic?t("Plage suspecte détectée","Suspect range detected"):t("Confirmer le blocage","Confirm range block"))
            .setMessage(message).setPositiveButton(t("Bloquer la plage","Block range"),(d,w)->{
                Set<String> current=new TreeSet<>(ranges(a));
                if(ShieldRanges.covered(r,current)){Ui.toast(a,t("Cette plage est déjà couverte","This range is already covered"));return;}
                if(current.size()>=ShieldRanges.MAX_RULES){Ui.toast(a,t("Limite de 100 plages","100-range limit"));return;}
                current.add(r.key());prefs(a).edit().putStringSet("blocked_ranges",current).apply();
                Ui.toast(a,t("Plage ajoutée à Shield","Range added to Shield"));if(changed!=null)changed.run();
            }).setNegativeButton(t("Annuler","Cancel"),null).show();
    }
}
