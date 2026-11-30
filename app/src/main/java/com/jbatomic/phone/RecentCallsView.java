package com.jbatomic.phone;

import android.Manifest;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CallLog;
import android.provider.ContactsContract;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.*;

/** Compact, theme-aware call history with a recycled ListView and fixed search/filters. */
final class RecentCallsView {
    final MainActivity a;
    final LinearLayout root,filters;
    final EditText search;
    final ListView list;
    final TextView empty;
    final HistoryAdapter adapter;
    final ArrayList<RecentCalls.Entry> entries=new ArrayList<>();
    final Map<String,HistoryLine> lines=new HashMap<>();
    final ZoneId zone=ZoneId.systemDefault();
    String failure=null;
    boolean loading=false;
    long lastRefresh=0;
    RecentCallsView(MainActivity activity,LinearLayout root){
        a=activity;this.root=root;
        root.setFocusableInTouchMode(true);root.requestFocus();
        LinearLayout searchBox=Ui.row(a);
        searchBox.setPadding(dp(13),0,dp(6),0);searchBox.setBackground(Ui.shape(a,Ui.PANEL,18));
        root.addView(searchBox,new LinearLayout.LayoutParams(-1,dp(50)));
        searchBox.addView(CallDesign.icon(a,CallDesign.SEARCH,secondary(Ui.PANEL)),new LinearLayout.LayoutParams(dp(21),dp(21)));
        search=new EditText(a);search.setSingleLine(true);search.setTextSize(15*Ui.scale);
        search.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        search.setTextColor(Ui.foreground(Ui.PANEL));search.setHintTextColor(secondary(Ui.PANEL));search.setHint(t("Rechercher un nom ou numéro","Search name or number"));
        search.setBackground(null);search.setPadding(dp(10),0,dp(4),0);
        searchBox.addView(search,new LinearLayout.LayoutParams(0,-1,1));
        TextView clear=Ui.text(a,"×",24,secondary(Ui.PANEL),false);Ui.center(clear);clear.setContentDescription(t("Effacer la recherche","Clear search"));clear.setFocusable(true);clear.setOnClickListener(v->search.setText(""));
        searchBox.addView(clear,new LinearLayout.LayoutParams(dp(44),-1));clear.setVisibility(View.GONE);
        HorizontalScrollView chips=new HorizontalScrollView(a);chips.setHorizontalScrollBarEnabled(false);
        filters=Ui.row(a);chips.addView(filters,new HorizontalScrollView.LayoutParams(-2,-2));
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.setMargins(0,dp(8),0,dp(4));root.addView(chips,cp);renderFilters();
        empty=Ui.text(a,"",14,Ui.MUTED,false);Ui.center(empty);empty.setPadding(dp(8),dp(12),dp(8),dp(12));root.addView(empty,new LinearLayout.LayoutParams(-1,-2));
        list=new ListView(a);list.setDivider(null);list.setDividerHeight(0);list.setCacheColorHint(android.graphics.Color.TRANSPARENT);
        list.setSelector(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));list.setVerticalScrollBarEnabled(false);
        list.setPadding(0,0,0,dp(8));list.setClipToPadding(false);
        adapter=new HistoryAdapter();list.setAdapter(adapter);root.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        list.setOnItemClickListener((parent,v,position,id)->{Object item=adapter.getItem(position);if(item instanceof RecentCalls.Group)details((RecentCalls.Group)item);});
        list.setOnItemLongClickListener((parent,v,position,id)->{Object item=adapter.getItem(position);if(item instanceof RecentCalls.Group){RecentCalls.Entry e=((RecentCalls.Group)item).first();if(e.dialable())a.numberActions(e.number,true);return true;}return false;});
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){clear.setVisibility(s.length()==0?View.GONE:View.VISIBLE);update();}
            public void afterTextChanged(Editable e){}
        });
    }
    int dp(int n){return Ui.dp(a,n);}
    String t(String f,String e){return Ui.t(f,e);}
    static int secondary(int bg){return android.graphics.Color.luminance(bg)>.42?0xff45566d:0xffa8bbd1;}
    int accent(int type){boolean light=android.graphics.Color.luminance(Ui.PANEL)>.42;
        switch(type){case RecentCalls.TYPE_MISSED:return light?0xffb91c31:0xffff8794;case RecentCalls.TYPE_OUT:return light?0xff08734f:0xff53dcb0;case RecentCalls.TYPE_IN:return light?0xff075a9c:0xff76c9ff;default:return secondary(Ui.PANEL);}
    }
    String direction(int type){switch(type){case RecentCalls.TYPE_IN:return t("Entrant","Incoming");case RecentCalls.TYPE_OUT:return t("Sortant","Outgoing");case RecentCalls.TYPE_MISSED:return t("Manqué","Missed");case RecentCalls.TYPE_REJECTED:return t("Refusé","Rejected");case RecentCalls.TYPE_BLOCKED:return t("Bloqué","Blocked");default:return t("Autre","Other");}}
    int symbol(int type){switch(type){case RecentCalls.TYPE_IN:return CallDesign.INCOMING;case RecentCalls.TYPE_OUT:return CallDesign.OUTGOING;case RecentCalls.TYPE_MISSED:return CallDesign.MISSED;case RecentCalls.TYPE_BLOCKED:case RecentCalls.TYPE_REJECTED:return CallDesign.SHIELD;default:return CallDesign.EAR;}}
    String display(RecentCalls.Entry e){return !e.name.isEmpty()?e.name:e.dialable()?e.number:t("Numéro inconnu / privé","Unknown / private number");}
    String time(long millis){return android.text.format.DateFormat.getTimeFormat(a).format(new Date(millis));}
    String duration(long s){return s>=3600?String.format(Locale.ROOT,"%d:%02d:%02d",s/3600,(s/60)%60,s%60):String.format(Locale.ROOT,"%d:%02d",s/60,s%60);}
    String dayLabel(LocalDate day){
        LocalDate today=LocalDate.now(zone);
        if(day.equals(today))return t("Aujourd’hui","Today");
        if(day.equals(today.minusDays(1)))return t("Hier","Yesterday");
        return day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(Locale.getDefault()));
    }
    void renderFilters(){
        filters.removeAllViews();
        String[] names={t("Tous","All"),t("Manqués","Missed"),t("Entrants","Incoming"),t("Sortants","Outgoing"),t("Bloqués / refusés","Blocked / rejected")};
        for(int i=0;i<names.length;i++){final int index=i;boolean active=a.historyFilter==i;
            int bg=active?Ui.BLUE:Ui.PANEL;
            TextView chip=Ui.text(a,names[i],13,Ui.foreground(bg),active);Ui.center(chip);chip.setPadding(dp(13),dp(8),dp(13),dp(8));chip.setMinHeight(dp(44));
            Ui.surface(a,chip,bg,22);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.setMargins(0,0,dp(6),0);filters.addView(chip,lp);
            chip.setSelected(active);chip.setFocusable(true);chip.setOnClickListener(v->{a.historyFilter=index;renderFilters();update();list.setSelection(0);});
        }
    }
    void refresh(){
        if(loading||SystemClockCompat.now()-lastRefresh<700)return;
        loading=true;lastRefresh=SystemClockCompat.now();failure=null;update();
        a.contactsWorker.execute(()->{
            ArrayList<RecentCalls.Entry> loaded=new ArrayList<>();String error=null;
            Map<String,HistoryLine> resolved=new HashMap<>();
            try{
                if(a.checkSelfPermission(Manifest.permission.READ_CALL_LOG)!=PackageManager.PERMISSION_GRANTED)throw new SecurityException();
                Set<String> favorites=new HashSet<>(a.getSharedPreferences("favorites",Context.MODE_PRIVATE).getStringSet("numbers",Collections.emptySet()));
                String[] columns={CallLog.Calls.NUMBER,CallLog.Calls.CACHED_NAME,CallLog.Calls.DATE,CallLog.Calls.DURATION,CallLog.Calls.TYPE,CallLog.Calls.NUMBER_PRESENTATION,CallLog.Calls.PHONE_ACCOUNT_ID,CallLog.Calls.PHONE_ACCOUNT_COMPONENT_NAME};
                try(Cursor c=a.getContentResolver().query(CallLog.Calls.CONTENT_URI,columns,null,null,CallLog.Calls.DATE+" DESC")){
                    while(c!=null&&loaded.size()<500&&c.moveToNext()){
                        if(Thread.currentThread().isInterrupted())return;
                        String raw=c.getInt(5)==CallLog.Calls.PRESENTATION_ALLOWED?c.getString(0):"";
                        if(raw==null)raw="";
                        String cached=raw.isEmpty()?"":c.getString(1),known=raw.isEmpty()?null:Advanced.lookup(a,raw);
                        String account=String.valueOf(c.getString(7))+"/"+String.valueOf(c.getString(6));
                        if(!resolved.containsKey(account))resolved.put(account,HistoryLine.resolve(a,c.getString(7),c.getString(6)));
                        loaded.add(new RecentCalls.Entry(raw,known!=null?known:cached,account,c.getLong(2),c.getLong(3),c.getInt(4),favorites.contains(ShieldRules.normalize(raw)),known!=null));
                    }
                }
            }catch(SecurityException e){error=t("Autorisation du journal refusée","Call history permission denied");}
            catch(RuntimeException e){error=t("Journal indisponible","Call history unavailable");}
            final String result=error;
            a.runOnUiThread(()->{
                if(a.isDestroyed()||a.recentsView!=this||a.tab!=1)return;
                loading=false;failure=result;entries.clear();entries.addAll(loaded);lines.clear();lines.putAll(resolved);update();
            });
        });
    }
    void update(){
        List<RecentCalls.Group> groups=RecentCalls.groups(entries,a.historyFilter,search.getText().toString(),zone);
        adapter.rows.clear();LocalDate prev=null;
        for(RecentCalls.Group g:groups){if(!g.day.equals(prev)){adapter.rows.add(g.day);prev=g.day;}adapter.rows.add(g);}
        adapter.notifyDataSetChanged();
        empty.setVisibility(groups.isEmpty()?View.VISIBLE:View.GONE);
        if(groups.isEmpty())empty.setText(failure!=null?failure:loading?t("Chargement…","Loading…"):t("Aucun appel correspondant","No matching calls"));
    }
    private void details(RecentCalls.Group group){
        RecentCalls.Entry e=group.first();CallDesign.Sheet s=new CallDesign.Sheet(a,display(e),e.dialable()?e.number:t("Numéro non disponible","Number unavailable"));
        CallerBadge.render(a,s.body,e.number);
        if(e.dialable()){
            if(CallerBadge.reportable(e.number))Ui.button(a,s.body,t("Signaler ce numéro","Report this number"),()->{s.dialog.dismiss();CallerBadge.report(a,e.number,this::update);});
            CallDesign.primary(a,s.body,CallDesign.EAR,t("Rappeler","Call back"),Ui.GREEN,()->{s.dialog.dismiss();a.recallRecent(e.number);});
            Ui.button(a,s.body,t("Envoyer un SMS","Send SMS"),()->{s.dialog.dismiss();try{a.startActivity(new Intent(Intent.ACTION_SENDTO,Uri.fromParts("smsto",e.number,null)));}catch(RuntimeException ex){Ui.toast(a,t("Application SMS indisponible","SMS app unavailable"));}});
            Ui.button(a,s.body,t("Ajouter aux contacts","Add to contacts"),()->{s.dialog.dismiss();try{a.startActivity(new Intent(Intent.ACTION_INSERT_OR_EDIT).setType(ContactsContract.Contacts.CONTENT_ITEM_TYPE).putExtra(ContactsContract.Intents.Insert.PHONE,e.number));}catch(RuntimeException ex){Ui.toast(a,t("Contacts indisponibles","Contacts unavailable"));}});
            Ui.button(a,s.body,t("Plus d’actions","More actions"),()->{s.dialog.dismiss();a.numberActions(e.number,true);});
        }
        HistoryLine source=lines.get(e.account);
        if(source!=null)Ui.caption(a,s.body,t("Ligne utilisée : ","Line used: ")+source.full());
        Ui.caption(a,s.body,t("HISTORIQUE","HISTORY")+" • "+group.calls.size());
        for(RecentCalls.Entry item:group.calls){
            LinearLayout row=Ui.row(a);row.setPadding(dp(8),dp(8),dp(8),dp(8));s.body.addView(row,new LinearLayout.LayoutParams(-1,-2));
            row.addView(CallDesign.icon(a,symbol(item.type),Ui.MUTED),new LinearLayout.LayoutParams(dp(21),dp(21)));
            TextView text=Ui.text(a,direction(item.type)+" • "+time(item.date)+(item.duration>0?" • "+duration(item.duration):""),14,Ui.TEXT,false);text.setPadding(dp(10),0,0,0);row.addView(text,new LinearLayout.LayoutParams(0,-2,1));
        }
        s.show(a);
    }
    private final class HistoryAdapter extends BaseAdapter {
        final ArrayList<Object> rows=new ArrayList<>();
        public int getCount(){return rows.size();}
        public Object getItem(int position){return rows.get(position);}
        public long getItemId(int position){return position;}
        public int getViewTypeCount(){return 2;}
        public int getItemViewType(int p){return getItem(p) instanceof LocalDate?0:1;}
        public boolean areAllItemsEnabled(){return false;}
        public boolean isEnabled(int p){return getItemViewType(p)==1;}
        public View getView(int p,View recycled,android.view.ViewGroup parent){
            Object item=getItem(p);
            if(item instanceof LocalDate){
                TextView heading=recycled instanceof TextView?(TextView)recycled:Ui.text(a,"",13,Ui.MUTED,true);
                heading.setText(dayLabel((LocalDate)item));heading.setPadding(dp(5),dp(14),dp(4),dp(7));return heading;
            }
            HistoryRow row=recycled instanceof HistoryRow?(HistoryRow)recycled:new HistoryRow();row.bind((RecentCalls.Group)item);return row;
        }
    }
    private final class HistoryRow extends LinearLayout{
        final LinearLayout line,avatar,info,meta,callButton,lineBadge;
        final TextView title,number,summary,clock,initial,simLabel,reputation;
        final View simIcon;
        View typeIcon;
        RecentCalls.Group group;
        HistoryRow(){
            super(a);setOrientation(VERTICAL);setPadding(0,dp(2),0,dp(2));
            line=Ui.row(a);line.setPadding(dp(11),dp(8),dp(7),dp(8));line.setMinimumHeight(dp(74));Ui.surface(a,line,Ui.PANEL,Math.min(18,Ui.rounding));addView(line,new LayoutParams(-1,-2));
            avatar=Ui.column(a);avatar.setGravity(Gravity.CENTER);line.addView(avatar,new LayoutParams(dp(44),dp(44)));
            initial=Ui.text(a,"",17,Ui.TEXT,true);Ui.center(initial);avatar.addView(initial,new LayoutParams(-1,-1));
            info=Ui.column(a);info.setPadding(dp(10),0,dp(4),0);line.addView(info,new LayoutParams(0,-2,1));
            title=Ui.text(a,"",15,Ui.foreground(Ui.PANEL),true);title.setMaxLines(1);title.setEllipsize(TextUtils.TruncateAt.END);info.addView(title);
            number=Ui.text(a,"",12,secondary(Ui.PANEL),false);number.setSingleLine(true);number.setEllipsize(TextUtils.TruncateAt.END);info.addView(number);
            meta=Ui.row(a);info.addView(meta);summary=Ui.text(a,"",12,secondary(Ui.PANEL),false);summary.setMaxLines(2);meta.addView(summary,new LayoutParams(0,-2,1));
            reputation=Ui.text(a,"",11,secondary(Ui.PANEL),true);reputation.setMaxLines(2);info.addView(reputation,new LayoutParams(-1,-2));
            lineBadge=Ui.row(a);info.addView(lineBadge,new LayoutParams(-1,-2));
            simIcon=CallDesign.icon(a,CallDesign.SIM,secondary(Ui.PANEL));lineBadge.addView(simIcon,new LayoutParams(dp(14),dp(14)));
            simLabel=Ui.text(a,"",11,secondary(Ui.PANEL),true);simLabel.setPadding(dp(4),0,0,0);simLabel.setSingleLine(true);simLabel.setEllipsize(TextUtils.TruncateAt.END);lineBadge.addView(simLabel,new LayoutParams(0,-2,1));
            LinearLayout right=Ui.column(a);right.setGravity(Gravity.CENTER);line.addView(right,new LayoutParams(dp(56),-2));
            clock=Ui.text(a,"",11,secondary(Ui.PANEL),false);Ui.center(clock);right.addView(clock,new LayoutParams(-1,-2));
            callButton=Ui.row(a);callButton.setGravity(Gravity.CENTER);int bg=Ui.mix(Ui.PANEL,Ui.GREEN);Ui.surface(a,callButton,bg,24);
            callButton.addView(CallDesign.icon(a,CallDesign.EAR,Ui.foreground(bg)),new LayoutParams(dp(21),dp(21)));right.addView(callButton,new LayoutParams(dp(48),dp(48)));
            callButton.setFocusable(false);callButton.setOnClickListener(v->{if(group!=null&&group.first().dialable())a.recallRecent(group.first().number);});
            line.setOnClickListener(v->{if(group!=null)details(group);});line.setOnLongClickListener(v->{if(group!=null&&group.first().dialable())a.numberActions(group.first().number,true);return true;});
        }
        void bind(RecentCalls.Group g){
            group=g;RecentCalls.Entry e=g.first();String name=display(e);
            int color=accent(e.type),bg=Ui.mix(Ui.PANEL,color);
            avatar.setBackground(Ui.shape(a,bg,24));initial.setTextColor(Ui.foreground(bg));
            initial.setText(e.publicNumber?"ⓘ":e.name.isEmpty()?"#":initials(e.name));title.setText((e.favorite?"★ ":"")+name);
            title.setTextColor(e.type==RecentCalls.TYPE_MISSED?color:Ui.foreground(Ui.PANEL));
            number.setVisibility(!e.name.isEmpty()&&e.dialable()?View.VISIBLE:View.GONE);number.setText(e.number);
            if(typeIcon!=null)meta.removeView(typeIcon);typeIcon=CallDesign.icon(a,symbol(e.type),color);
            LinearLayout.LayoutParams ip=new LayoutParams(dp(16),dp(16));ip.rightMargin=dp(4);meta.addView(typeIcon,0,ip);
            summary.setTextColor(color);summary.setText(direction(e.type)+(g.calls.size()>1?" • "+g.calls.size()+" "+t("appels","calls"):e.duration>0?" • "+duration(e.duration):"")+(e.publicNumber?" • "+t("Public","Public"):""));
            CallerReputation.Kind kind=CallerBadge.kind(a,e.number);
            reputation.setVisibility(kind==CallerReputation.Kind.NONE||kind==CallerReputation.Kind.PUBLIC?View.GONE:View.VISIBLE);
            reputation.setText(CallerBadge.label(kind));
            int alert=android.graphics.Color.luminance(Ui.PANEL)>.42?CallerBadge.color(kind):kind==CallerReputation.Kind.TRUSTED?0xff53dcb0:kind==CallerReputation.Kind.REPORTED_SCAM||kind==CallerReputation.Kind.REPORTED_SPAM||kind==CallerReputation.Kind.BLOCKED?0xffff8794:0xffffcc80;
            reputation.setTextColor(alert);
            HistoryLine source=lines.get(e.account);
            lineBadge.setVisibility(source==null?View.GONE:View.VISIBLE);
            if(source!=null){
                simLabel.setText(source.full());
                simLabel.setTextColor(source.slot==1?accent(RecentCalls.TYPE_IN):secondary(Ui.PANEL));
                lineBadge.setContentDescription(t("Ligne utilisée : ","Line used: ")+source.full());
            }else simLabel.setText("");
            clock.setText(time(e.date));
            callButton.setVisibility(e.dialable()?View.VISIBLE:View.INVISIBLE);callButton.setContentDescription(t("Rappeler ","Call back ")+name);
            line.setContentDescription(name+", "+direction(e.type)+", "+time(e.date)+", "+(source==null?"":source.full()+", ")+g.calls.size()+" "+t("appels. Afficher les détails","calls. Show details"));
        }
    }
    static String initials(String s){
        String[] words=s.trim().split("\\s+");StringBuilder b=new StringBuilder();
        for(String w:words){if(!w.isEmpty()){int cp=w.codePointAt(0);if(Character.isLetterOrDigit(cp))b.appendCodePoint(Character.toUpperCase(cp));if(b.codePointCount(0,b.length())>=2)break;}}
        return b.length()==0?"#":b.toString();
    }
    private static final class SystemClockCompat {static long now(){return android.os.SystemClock.elapsedRealtime();}}
}
