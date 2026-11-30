package com.jbatomic.phone;
import android.Manifest;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.text.Collator;
import java.util.*;

/** Read-only account-aware contacts. Account source comes from RawContacts, not guessed email domains. */
final class ContactsView {
    final MainActivity a;final LinearLayout root;final EditText search;final TextView accountButton,favButton,summary;final ListView list;final Adapter adapter;
    final ArrayList<PhoneRow> rows=new ArrayList<>();final LinkedHashMap<String,String> accounts=new LinkedHashMap<>();
    String selected="",error="";boolean busy;long last=0;
    static final class Source{
        final String name,type;
        Source(String n,String t){name=n==null?"":n;type=t==null?"":t;}
        String key(){return android.util.Base64.encodeToString(type.getBytes(java.nio.charset.StandardCharsets.UTF_8),android.util.Base64.NO_WRAP)+":"+android.util.Base64.encodeToString(name.getBytes(java.nio.charset.StandardCharsets.UTF_8),android.util.Base64.NO_WRAP);}
    }
    static final class PhoneRow{
        final long id;final String name,number,key,label,lookup;final boolean starred,primary;
        PhoneRow(long i,String n,String p,String k,String l,String lookup,boolean s,boolean primary){id=i;name=n;number=p;key=k;label=l;this.lookup=lookup;starred=s;this.primary=primary;}
    }
    static final class Person{
        final long id;String name,lookup;boolean starred;final LinkedHashMap<String,PhoneRow> phones=new LinkedHashMap<>();final Set<String> sources=new LinkedHashSet<>();
        Person(PhoneRow r){id=r.id;name=r.name;lookup=r.lookup;add(r);}
        void add(PhoneRow r){starred|=r.starred;sources.add(r.label);String k=ContactBook.numberKey(r.number);PhoneRow old=phones.get(k);if(old==null||r.primary&&!old.primary)phones.put(k,r);}
        List<String> numbers(){ArrayList<String> n=new ArrayList<>();for(PhoneRow r:phones.values())n.add(r.number);return n;}
    }
    ContactsView(MainActivity a,LinearLayout root){
        this.a=a;this.root=root;selected=a.getSharedPreferences("contact_view",0).getString("account","");
        root.setFocusableInTouchMode(true);root.requestFocus();
        LinearLayout bar=Ui.row(a);bar.setPadding(dp(12),0,dp(8),0);bar.setBackground(Ui.shape(a,Ui.PANEL,18));root.addView(bar,new LinearLayout.LayoutParams(-1,dp(50)));
        bar.addView(CallDesign.icon(a,CallDesign.SEARCH,secondary()),new LinearLayout.LayoutParams(dp(20),dp(20)));
        search=new EditText(a);search.setSingleLine(true);search.setTextSize(15*Ui.scale);search.setTextColor(Ui.foreground(Ui.PANEL));search.setHintTextColor(secondary());search.setHint(t("Rechercher un contact","Search contacts"));search.setBackground(null);search.setPadding(dp(10),0,0,0);bar.addView(search,new LinearLayout.LayoutParams(0,-1,1));
        TextView plus=Ui.text(a,"+",26,Ui.foreground(Ui.PANEL),true);Ui.center(plus);plus.setContentDescription(t("Nouveau contact","New contact"));bar.addView(plus,new LinearLayout.LayoutParams(dp(48),-1));plus.setOnClickListener(v->addContact());
        LinearLayout controls=Ui.row(a);root.addView(controls,new LinearLayout.LayoutParams(-1,-2));
        accountButton=chip(controls,t("Tous les comptes","All accounts"),2);accountButton.setOnClickListener(v->selectAccount());
        favButton=chip(controls,t("Favoris","Favorites"),1);favButton.setOnClickListener(v->{a.favoriteOnly=!a.favoriteOnly;update();});
        summary=Ui.text(a,"",12,Ui.MUTED,false);summary.setPadding(dp(5),dp(5),0,dp(6));root.addView(summary);
        list=new ListView(a);list.setDivider(null);list.setCacheColorHint(android.graphics.Color.TRANSPARENT);list.setFastScrollEnabled(true);list.setSelector(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));adapter=new Adapter();list.setAdapter(adapter);root.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int x,int c,int f){}public void afterTextChanged(Editable e){}public void onTextChanged(CharSequence s,int x,int b,int c){update();list.setSelection(0);}});
    }
    int dp(int n){return Ui.dp(a,n);}String t(String f,String e){return Ui.t(f,e);}int secondary(){return RecentCallsView.secondary(Ui.PANEL);}
    TextView chip(LinearLayout p,String text,int weight){TextView v=Ui.text(a,text,13,Ui.foreground(Ui.PANEL),true);Ui.center(v);v.setMaxLines(2);v.setMinHeight(dp(48));v.setPadding(dp(6),dp(7),dp(6),dp(7));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,weight);lp.setMargins(0,dp(7),dp(4),dp(5));p.addView(v,lp);Ui.surface(a,v,Ui.PANEL,16);return v;}
    String sourceLabel(Source s){
        if(s.type.isEmpty()&&s.name.isEmpty())return t("Téléphone / local","Phone / local");
        String type=s.type.toLowerCase(Locale.ROOT);
        String title=type.equals("com.google")?"Google":type.contains("exchange")?"Exchange":type.contains("sim")?"SIM":type.contains("local")?t("Téléphone","Phone"):s.type.isEmpty()?t("Autre compte","Other account"):s.type;
        return s.name.isEmpty()?title:title+" • "+s.name;
    }
    void refresh(){
        long now=android.os.SystemClock.elapsedRealtime();if(busy||now-last<500)return;busy=true;last=now;error="";update();
        a.contactsWorker.execute(()->{
            ArrayList<PhoneRow> result=new ArrayList<>();LinkedHashMap<String,String> found=new LinkedHashMap<>();String failure="";
            try{
                if(a.checkSelfPermission(Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED)throw new SecurityException();
                Map<Long,Source> raw=new HashMap<>();
                try(Cursor c=a.getContentResolver().query(ContactsContract.RawContacts.CONTENT_URI,new String[]{ContactsContract.RawContacts._ID,ContactsContract.RawContacts.ACCOUNT_NAME,ContactsContract.RawContacts.ACCOUNT_TYPE},ContactsContract.RawContacts.DELETED+"=0",null,null)){
                    while(c!=null&&c.moveToNext())raw.put(c.getLong(0),new Source(c.getString(1),c.getString(2)));
                }
                String[] columns={Phone.CONTACT_ID,Phone.DISPLAY_NAME,Phone.NUMBER,Phone.RAW_CONTACT_ID,Phone.STARRED,Phone.LOOKUP_KEY,Phone.IS_SUPER_PRIMARY};
                try(Cursor c=a.getContentResolver().query(Phone.CONTENT_URI,columns,null,null,null)){
                    while(c!=null&&c.moveToNext()){
                        if(Thread.currentThread().isInterrupted())return;
                        String n=c.getString(2);if(n==null||n.trim().isEmpty())continue;
                        Source s=raw.get(c.getLong(3));String key=s==null?"unavailable":s.key(),label=s==null?t("Source non disponible","Source unavailable"):sourceLabel(s);found.put(key,label);
                        String name=c.getString(1);result.add(new PhoneRow(c.getLong(0),name==null||name.trim().isEmpty()?n:name,n,key,label,c.getString(5),c.getInt(4)!=0,c.getInt(6)!=0));
                    }
                }
            }catch(SecurityException e){failure=t("Autorisation des contacts refusée","Contact permission denied");}
            catch(RuntimeException e){android.util.Log.w("AtomicContacts","Contact query failed",e);failure=t("Contacts indisponibles","Contacts unavailable");}
            final String message=failure;
            a.runOnUiThread(()->{if(a.isDestroyed()||a.contactsView!=this||a.tab!=2)return;busy=false;error=message;rows.clear();rows.addAll(result);accounts.clear();accounts.putAll(found);if(!selected.isEmpty()&&!accounts.containsKey(selected))selected="";update();});
        });
    }
    void selectAccount(){
        ArrayList<String> keys=new ArrayList<>(),labels=new ArrayList<>();keys.add("");labels.add(t("Tous les comptes","All accounts"));
        ArrayList<Map.Entry<String,String>> sorted=new ArrayList<>(accounts.entrySet());sorted.sort(Map.Entry.comparingByValue(Collator.getInstance()));
        for(Map.Entry<String,String> e:sorted){keys.add(e.getKey());labels.add(e.getValue());}
        new android.app.AlertDialog.Builder(a).setTitle(t("Afficher les contacts de","Show contacts from")).setSingleChoiceItems(labels.toArray(new String[0]),keys.indexOf(selected),(d,w)->{selected=keys.get(w);a.getSharedPreferences("contact_view",0).edit().putString("account",selected).apply();d.dismiss();update();list.setSelection(0);}).setNegativeButton(t("Annuler","Cancel"),null).show();
    }
    boolean favorite(Person p){if(p.starred)return true;Set<String> f=a.getSharedPreferences("favorites",0).getStringSet("numbers",Collections.emptySet());for(String n:p.numbers())if(f.contains(ShieldRules.normalize(n)))return true;return false;}
    void update(){
        accountButton.setText((selected.isEmpty()?t("Tous les comptes","All accounts"):accounts.getOrDefault(selected,t("Compte","Account")))+" ▾");
        int bg=a.favoriteOnly?Ui.BLUE:Ui.PANEL;Ui.surface(a,favButton,bg,16);favButton.setTextColor(Ui.foreground(bg));favButton.setText("★ "+t("Favoris","Favorites"));
        LinkedHashMap<Long,Person> people=new LinkedHashMap<>();
        for(PhoneRow r:rows)if(selected.isEmpty()||selected.equals(r.key)){Person p=people.get(r.id);if(p==null)people.put(r.id,new Person(r));else p.add(r);}
        LinkedHashMap<String,Person> unique=new LinkedHashMap<>();
        for(Person p:people.values()){String key=ContactBook.identity(p.name,p.numbers());Person existing=unique.get(key);if(existing==null)unique.put(key,p);else{for(PhoneRow r:p.phones.values())existing.add(r);existing.sources.addAll(p.sources);existing.starred|=p.starred;}}
        ArrayList<Person> visible=new ArrayList<>();String query=search.getText().toString();
        for(Person p:unique.values())if((!a.favoriteOnly||favorite(p))&&ContactBook.matches(p.name,p.numbers(),query))visible.add(p);
        Collator collator=Collator.getInstance();collator.setStrength(Collator.PRIMARY);visible.sort((x,y)->collator.compare(x.name,y.name));
        adapter.items.clear();String prev="";
        for(Person p:visible){String folded=ContactBook.fold(p.name).trim();int cp=folded.isEmpty()?0:folded.codePointAt(0);String heading=Character.isLetter(cp)?new String(Character.toChars(Character.toUpperCase(cp))):"#";if(!heading.equals(prev)){adapter.items.add(heading);prev=heading;}adapter.items.add(p);}
        adapter.notifyDataSetChanged();summary.setText(!error.isEmpty()?error:busy&&rows.isEmpty()?t("Chargement…","Loading…"):visible.size()+" "+t("contacts","contacts"));
    }
    void addContact(){try{a.startActivity(new Intent(Intent.ACTION_INSERT,ContactsContract.Contacts.CONTENT_URI));}catch(RuntimeException e){Ui.toast(a,t("Application Contacts indisponible","Contacts unavailable"));}}
    void choose(Person p,java.util.function.Consumer<String> action){List<String> ns=p.numbers();if(ns.size()==1){action.accept(ns.get(0));return;}new android.app.AlertDialog.Builder(a).setTitle(t("Choisir un numéro","Choose number")).setItems(ns.toArray(new String[0]),(d,w)->action.accept(ns.get(w))).setNegativeButton(t("Annuler","Cancel"),null).show();}
    void details(Person p){
        CallDesign.Sheet s=new CallDesign.Sheet(a,p.name,String.join(" • ",p.sources));
        for(PhoneRow r:p.phones.values()){
            Ui.caption(a,s.body,r.number);
            CallDesign.primary(a,s.body,CallDesign.EAR,t("Appeler","Call"),Ui.GREEN,()->{s.dialog.dismiss();a.recallRecent(r.number);});
            Ui.button(a,s.body,t("Envoyer un SMS","Send SMS"),()->{s.dialog.dismiss();try{a.startActivity(new Intent(Intent.ACTION_SENDTO,Uri.fromParts("smsto",r.number,null)));}catch(RuntimeException e){Ui.toast(a,t("Application SMS indisponible","SMS unavailable"));}});
        }
        Ui.button(a,s.body,t("Voir / modifier la fiche","View / edit contact"),()->{s.dialog.dismiss();try{Uri uri=ContactsContract.Contacts.getLookupUri(p.id,p.lookup);a.startActivity(new Intent(Intent.ACTION_VIEW,uri));}catch(RuntimeException e){Ui.toast(a,t("Fiche indisponible","Contact unavailable"));}});
        Ui.button(a,s.body,t("Plus d’actions","More actions"),()->{s.dialog.dismiss();choose(p,n->a.numberActions(n,false));});s.show(a);
    }
    final class Adapter extends BaseAdapter {
        final List<Object> items=new ArrayList<>();
        public int getCount(){return items.size();}public Object getItem(int i){return items.get(i);}public long getItemId(int i){return i;}
        public int getViewTypeCount(){return 2;}public int getItemViewType(int i){return getItem(i) instanceof String?0:1;}public boolean areAllItemsEnabled(){return false;}public boolean isEnabled(int i){return getItemViewType(i)==1;}
        public View getView(int i,View recycled,ViewGroup parent){
            Object o=getItem(i);if(o instanceof String){TextView h=recycled instanceof TextView?(TextView)recycled:Ui.text(a,"",13,Ui.MUTED,true);h.setPadding(dp(6),dp(10),0,dp(5));h.setText((String)o);return h;}
            ContactRow row=recycled instanceof ContactRow?(ContactRow)recycled:new ContactRow();row.bind((Person)o);return row;
        }
    }
    final class ContactRow extends LinearLayout{
        final LinearLayout line;final TextView avatar,name,sub;final View call;Person person;
        ContactRow(){
            super(a);setOrientation(VERTICAL);setPadding(0,dp(2),0,dp(2));line=Ui.row(a);line.setMinimumHeight(dp(68));line.setPadding(dp(10),dp(7),dp(7),dp(7));Ui.surface(a,line,Ui.PANEL,Math.min(18,Ui.rounding));addView(line,new LayoutParams(-1,-2));
            int bg=Ui.mix(Ui.PANEL,Ui.BLUE);avatar=Ui.text(a,"",16,Ui.foreground(bg),true);Ui.center(avatar);avatar.setBackground(Ui.shape(a,bg,24));line.addView(avatar,new LayoutParams(dp(44),dp(44)));
            LinearLayout info=Ui.column(a);info.setPadding(dp(10),0,dp(4),0);line.addView(info,new LayoutParams(0,-2,1));name=Ui.text(a,"",15,Ui.foreground(Ui.PANEL),true);name.setSingleLine(true);name.setEllipsize(TextUtils.TruncateAt.END);info.addView(name);
            sub=Ui.text(a,"",12,secondary(),false);sub.setMaxLines(2);sub.setEllipsize(TextUtils.TruncateAt.END);info.addView(sub);
            LinearLayout action=Ui.row(a);action.setGravity(Gravity.CENTER);int green=Ui.mix(Ui.PANEL,Ui.GREEN);Ui.surface(a,action,green,24);action.addView(CallDesign.icon(a,CallDesign.EAR,Ui.foreground(green)),new LayoutParams(dp(22),dp(22)));line.addView(action,new LayoutParams(dp(48),dp(48)));call=action;
            line.setOnClickListener(v->{if(person!=null)details(person);});line.setOnLongClickListener(v->{if(person!=null)choose(person,n->a.numberActions(n,false));return true;});call.setOnClickListener(v->{if(person!=null)choose(person,a::recallRecent);});
        }
        void bind(Person p){person=p;avatar.setText(RecentCallsView.initials(p.name));name.setText((favorite(p)?"★ ":"")+p.name);List<String> ns=p.numbers();sub.setText(ns.get(0)+(ns.size()>1?" • +"+(ns.size()-1):"")+"\n"+String.join(" · ",p.sources));call.setContentDescription(t("Appeler ","Call ")+p.name);}
    }
}
