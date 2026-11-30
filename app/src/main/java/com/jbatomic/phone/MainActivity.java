package com.jbatomic.phone;
import android.Manifest;
import android.app.*;
import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.provider.CallLog;
import android.provider.ContactsContract;
import android.telecom.*;
import android.widget.*;
import java.util.*;
public class MainActivity extends Activity {
    EditText number; LinearLayout root; String draft=""; int tab=0,step=0; boolean setupMode=false,waiting=false;
    String t(String f,String e){return Ui.t(f,e);}
    TelecomManager telecom(){return getSystemService(TelecomManager.class);}
    boolean allowed(String p){return checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED;}
    boolean role(String r){RoleManager m=getSystemService(RoleManager.class);return m.isRoleAvailable(r)&&m.isRoleHeld(r);}
    void requestRole(String r){RoleManager m=getSystemService(RoleManager.class);if(m.isRoleAvailable(r)&&!m.isRoleHeld(r))startActivityForResult(m.createRequestRoleIntent(r),11);else Ui.toast(this,t("Rôle déjà actif ou indisponible","Role active or unavailable"));}
    @Override public void onCreate(Bundle b){super.onCreate(b);if(b!=null){draft=b.getString("draft","");tab=b.getInt("tab");step=b.getInt("step");setupMode=b.getBoolean("setup");waiting=b.getBoolean("waiting");}else readIntent(getIntent());if(setupMode)setup();else if(!getSharedPreferences("setup",MODE_PRIVATE).getBoolean("seen",false))beginSetup();else showTab(tab);}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("draft",draft);b.putInt("tab",tab);b.putInt("step",step);b.putBoolean("setup",setupMode);b.putBoolean("waiting",waiting);}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);readIntent(i);if(!setupMode)home();}
    void readIntent(Intent i){if(i!=null&&i.getData()!=null&&"tel".equals(i.getData().getScheme())){draft=i.getData().getSchemeSpecificPart();tab=0;}}
    void showTab(int n){tab=n;switch(n){case 1:showRecords(true);break;case 2:showRecords(false);break;case 3:shield();break;case 4:settings();break;default:home();}}
    void page(int selected,String title){
        tab=selected;LinearLayout frame=Ui.frame(this);
        LinearLayout header=Ui.row(this);header.setPadding(Ui.dp(this,16),Ui.dp(this,8),Ui.dp(this,16),Ui.dp(this,8));frame.addView(header);
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.ic_atomic_phone);header.addView(logo,new LinearLayout.LayoutParams(Ui.dp(this,38),Ui.dp(this,38)));
        LinearLayout brand=Ui.column(this);brand.setPadding(Ui.dp(this,10),0,0,0);header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));brand.addView(Ui.text(this,"ATOMIC Phone",20,Ui.TEXT,true));brand.addView(Ui.text(this,"JB Atomic Industries",11,Ui.MUTED,false));header.addView(Ui.text(this,"ALPHA",10,Ui.BLUE,true));
        root=Ui.content(this,frame);Ui.title(this,root,title);
        LinearLayout nav=Ui.row(this);nav.setBackgroundColor(Ui.PANEL);nav.setPadding(Ui.dp(this,3),Ui.dp(this,5),Ui.dp(this,3),Ui.dp(this,5));frame.addView(nav);
        String[] names={t("Clavier","Dial"),t("Récents","Recents"),t("Contacts","Contacts"),"Shield",t("Réglages","Settings")};
        String[] icons={"⠿","◷","♙","◇","⚙"};
        for(int i=0;i<names.length;i++){final int index=i;LinearLayout item=Ui.column(this);item.setGravity(android.view.Gravity.CENTER);if(i==selected)item.setBackground(Ui.shape(this,0xff25415a,16));nav.addView(item,new LinearLayout.LayoutParams(0,Ui.dp(this,58),1));TextView icon=Ui.text(this,icons[i],23,i==selected?Ui.BLUE:Ui.MUTED,true);Ui.center(icon);item.addView(icon);TextView label=Ui.text(this,names[i],10,i==selected?Ui.BLUE:Ui.MUTED,i==selected);Ui.center(label);item.addView(label);item.setContentDescription(names[i]);item.setFocusable(true);item.setOnClickListener(v->showTab(index));}
    }
    void home(){
        page(0,t("Clavier","Dial pad"));
        if(!role(RoleManager.ROLE_DIALER)){LinearLayout card=Ui.card(this,root);Ui.caption(this,card,t("ATOMIC Phone n’est pas votre téléphone par défaut.","ATOMIC Phone is not your default dialer."));Ui.action(this,card,t("Configurer","Set up"),Ui.BLUE,Ui.BG,this::beginSetup);}
        number=new EditText(this);number.setSingleLine();number.setInputType(android.text.InputType.TYPE_CLASS_PHONE);number.setShowSoftInputOnFocus(false);number.setTextColor(Ui.TEXT);number.setHintTextColor(Ui.MUTED);number.setTextSize(27);number.setGravity(android.view.Gravity.CENTER);number.setBackground(null);number.setHint(t("Composer un numéro","Enter number"));number.setText(draft);number.setSelection(number.length());root.addView(number,new LinearLayout.LayoutParams(-1,Ui.dp(this,62)));
        number.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){draft=s.toString();}public void afterTextChanged(android.text.Editable e){}});
        String[] keys={"1","2","3","4","5","6","7","8","9","*","0","#"};String[] letters={"","ABC","DEF","GHI","JKL","MNO","PQRS","TUV","WXYZ","","+",""};
        for(int row=0;row<4;row++){LinearLayout line=Ui.row(this);root.addView(line);for(int col=0;col<3;col++){final String k=keys[row*3+col];LinearLayout key=Ui.key(this,line,k,letters[row*3+col],()->insert(k));if(k.equals("0"))key.setOnLongClickListener(v->{insert("+");return true;});}}
        Ui.gap(this,root,8);LinearLayout actions=Ui.row(this);root.addView(actions);Button back=Ui.button(this,actions,"⌫",()->{int a=number.getSelectionStart(),b=number.getSelectionEnd();if(a<0||b<0){a=number.length();b=a;}int lo=Math.min(a,b),hi=Math.max(a,b);if(lo!=hi)number.getText().delete(lo,hi);else if(lo>0)number.getText().delete(lo-1,lo);});back.setContentDescription(t("Effacer un chiffre","Delete digit"));back.setOnLongClickListener(v->{number.setText("");return true;});Ui.weight(back);
        Button call=Ui.action(this,actions,t("☎  Appeler","☎  Call"),Ui.GREEN,Ui.BG,this::chooseLine);Ui.weight(call);LinearLayout.LayoutParams cp=(LinearLayout.LayoutParams)call.getLayoutParams();cp.weight=2;call.setLayoutParams(cp);
        TextView line=Ui.label(this,root,t("SIM / eSIM • sélection lors de l’appel","SIM / eSIM • choose when calling"),12);Ui.center(line);line.setTextColor(Ui.MUTED);
    }
    void insert(String s){int a=number.getSelectionStart(),b=number.getSelectionEnd();if(a<0||b<0){a=number.length();b=a;}number.getText().replace(Math.min(a,b),Math.max(a,b),s);}
    void beginSetup(){setupMode=true;step=0;waiting=false;setup();}
    void setup(){
        root=Ui.root(this);Ui.gap(this,root,18);ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.ic_atomic_phone);LinearLayout.LayoutParams il=new LinearLayout.LayoutParams(Ui.dp(this,82),Ui.dp(this,82));il.gravity=android.view.Gravity.CENTER;root.addView(logo,il);Ui.title(this,root,t("Bienvenue dans ATOMIC Phone","Welcome to ATOMIC Phone"));Ui.caption(this,root,t("Configuration initiale • étape ","Initial setup • step ")+(step+1)+"/4");
        String[] titles={t("Téléphone par défaut","Default phone"),t("Autorisations essentielles","Essential permissions"),t("Protection antispam","Spam protection"),t("Écran des appels entrants","Incoming call screen")};
        String[] desc={t("Autorisez ATOMIC Phone à gérer les appels. Cette version est expérimentale : utilisez un appareil de test.","Allow ATOMIC Phone to handle calls. This build is experimental: use a test device."),t("Téléphone, lignes SIM/eSIM, contacts, historique si le rôle Téléphone est actif et notifications. Chaque autorisation peut être refusée.","Phone, SIM/eSIM, contacts, call history if default dialer, and notifications. Each permission can be declined."),t("Autorisez Android à transmettre les appels éligibles à ATOMIC Shield. Le blocage reste désactivé jusqu’à votre choix.","Allow Android to pass eligible calls to ATOMIC Shield. Blocking stays off until enabled."),t("Autorisez l’affichage des appels entrants sur l’écran verrouillé si Android le demande.","Allow incoming calls on the lock screen if Android requires it.")};
        LinearLayout card=Ui.card(this,root);Ui.title(this,card,titles[step]);Ui.label(this,card,desc[step],16);
        Ui.action(this,root,t("Autoriser / continuer","Allow / continue"),Ui.BLUE,Ui.BG,this::setupRequest);Ui.button(this,root,t("Plus tard","Not now"),()->{if(!waiting)advanceSetup();});
        Ui.caption(this,root,t("Modifiable dans Réglages. Aucun accès Internet ni enregistrement audio demandé.","Change in Settings. No internet access or audio recording requested."));
    }
    void setupRequest(){
        if(waiting)return;
        if(step==0||step==2){
            String r=step==0?RoleManager.ROLE_DIALER:RoleManager.ROLE_CALL_SCREENING;RoleManager rm=getSystemService(RoleManager.class);
            if(!rm.isRoleAvailable(r)||rm.isRoleHeld(r)){advanceSetup();return;}
            try{waiting=true;startActivityForResult(rm.createRequestRoleIntent(r),21);}catch(RuntimeException e){waiting=false;advanceSetup();}
        }else if(step==1){
            ArrayList<String> p=new ArrayList<>();for(String x:new String[]{Manifest.permission.CALL_PHONE,Manifest.permission.READ_PHONE_STATE,Manifest.permission.READ_CONTACTS})if(!allowed(x))p.add(x);if(role(RoleManager.ROLE_DIALER)&&!allowed(Manifest.permission.READ_CALL_LOG))p.add(Manifest.permission.READ_CALL_LOG);if(Build.VERSION.SDK_INT>=33&&!allowed(Manifest.permission.POST_NOTIFICATIONS))p.add(Manifest.permission.POST_NOTIFICATIONS);
            if(p.isEmpty()){advanceSetup();return;}waiting=true;requestPermissions(p.toArray(new String[0]),22);
        }else if(Build.VERSION.SDK_INT>=34&&!getSystemService(NotificationManager.class).canUseFullScreenIntent()){
            try{waiting=true;startActivityForResult(new Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,Uri.parse("package:"+getPackageName())),23);}catch(RuntimeException e){waiting=false;advanceSetup();}
        }else advanceSetup();
    }
    void advanceSetup(){waiting=false;if(++step>=4){setupMode=false;getSharedPreferences("setup",MODE_PRIVATE).edit().putBoolean("seen",true).apply();home();}else setup();}
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(setupMode&&(req==21||req==23))advanceSetup();else if(req==11&&!setupMode)showTab(tab);}
    @Override public void onRequestPermissionsResult(int req,String[] p,int[] grants){super.onRequestPermissionsResult(req,p,grants);if(req==22&&setupMode)advanceSetup();else if((req==14||req==12)&&!setupMode)showTab(tab);else if(req==13&&!setupMode)Ui.toast(this,t("Appuyez sur Appeler pour continuer.","Tap Call to continue."));}
    void settings(){page(4,t("Réglages","Settings"));LinearLayout c=Ui.card(this,root);Ui.title(this,c,t("Intégration Android","Android integration"));Ui.label(this,c,t("Téléphone par défaut : ","Default phone: ")+(role(RoleManager.ROLE_DIALER)?t("actif","active"):t("inactif","inactive")),15);Ui.label(this,c,t("Filtrage d’appels : ","Call screening: ")+(role(RoleManager.ROLE_CALL_SCREENING)?t("actif","active"):t("inactif","inactive")),15);
        Ui.action(this,c,t("Assistant de configuration","Setup assistant"),Ui.BLUE,Ui.BG,this::beginSetup);
        Ui.button(this,c,t("Téléphone par défaut (test)","Default phone (test)"),()->requestRole(RoleManager.ROLE_DIALER));
        Ui.button(this,c,t("Autorisations Android","Android permissions"),()->{ArrayList<String> p=new ArrayList<>(Arrays.asList(Manifest.permission.CALL_PHONE,Manifest.permission.READ_PHONE_STATE,Manifest.permission.READ_CONTACTS));if(role(RoleManager.ROLE_DIALER))p.add(Manifest.permission.READ_CALL_LOG);if(Build.VERSION.SDK_INT>=33)p.add(Manifest.permission.POST_NOTIFICATIONS);requestPermissions(p.toArray(new String[0]),12);});
        if(Build.VERSION.SDK_INT>=34)Ui.button(this,c,t("Autorisation écran d’appel","Full-screen call permission"),()->{try{startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,Uri.parse("package:"+getPackageName())));}catch(RuntimeException e){Ui.toast(this,t("Paramètre indisponible","Setting unavailable"));}});
        LinearLayout rec=Ui.card(this,root);Ui.title(this,rec,"ATOMIC Recorder");Ui.caption(this,rec,t("Enregistrement non disponible : Android limite la capture des appels. Aucun audio n’est enregistré.","Recording unavailable: Android restricts call capture. No audio is recorded."));
        Ui.caption(this,root,"0.2.0-alpha • JB Atomic Industries");Ui.caption(this,root,t("Version expérimentale. Gardez le téléphone système disponible.","Experimental build. Keep the stock dialer available."));
    }
    void chooseLine(){
        String n=number.getText().toString().trim();if(n.isEmpty())return;
        if(checkSelfPermission(Manifest.permission.CALL_PHONE)!=PackageManager.PERMISSION_GRANTED || checkSelfPermission(Manifest.permission.READ_PHONE_STATE)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.CALL_PHONE,Manifest.permission.READ_PHONE_STATE},13);
            return;
        }
        try{
            List<PhoneAccountHandle> accounts=telecom().getCallCapablePhoneAccounts();
            if(accounts.size()<2){place(n,accounts.isEmpty()?null:accounts.get(0));return;}
            String[] labels=new String[accounts.size()+1];labels[0]=t("Ligne par défaut du système","System default line");
            for(int i=0;i<accounts.size();i++){PhoneAccount a=telecom().getPhoneAccount(accounts.get(i));labels[i+1]=a==null||a.getLabel()==null?"SIM / eSIM "+(i+1):a.getLabel().toString();}
            new AlertDialog.Builder(this).setTitle(t("Choisir la ligne","Choose line")).setItems(labels,(d,i)->place(n,i==0?null:accounts.get(i-1))).show();
        }catch(SecurityException e){Ui.toast(this,t("Autorisation de lecture des lignes refusée. Vérifiez les paramètres Android.","Call-account permission denied. Check Android settings."));}
        catch(RuntimeException e){Ui.toast(this,t("Impossible de lire les lignes","Unable to read call accounts"));}
    }
    void place(String n,PhoneAccountHandle h){
        // Permissions may change while the SIM selection dialog is visible.
        if(checkSelfPermission(Manifest.permission.CALL_PHONE)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.CALL_PHONE},13);
            return;
        }
        try{
            Bundle b=new Bundle();
            if(h!=null)b.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE,h);
            telecom().placeCall(Uri.fromParts("tel",n,null),b);
        }catch(SecurityException e){
            Ui.toast(this,t("Autorisation d'appel refusée.","Call permission denied."));
        }catch(RuntimeException e){
            Ui.toast(this,t("Appel impossible","Could not place call"));
        }
    }
    void showRecords(boolean history){
        page(history?1:2,history?t("Récents","Recents"):t("Contacts","Contacts"));
        String perm=history?Manifest.permission.READ_CALL_LOG:Manifest.permission.READ_CONTACTS;
        if(history&&!role(RoleManager.ROLE_DIALER)){Ui.caption(this,root,t("L’historique nécessite le rôle Téléphone par défaut.","Recents require the default phone role."));Ui.button(this,root,t("Configurer","Set up"),this::beginSetup);return;}
        if((history && checkSelfPermission(Manifest.permission.READ_CALL_LOG)!=PackageManager.PERMISSION_GRANTED)
            || (!history && checkSelfPermission(Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED)){
            Ui.caption(this,root,t("Autorisez l’accès pour afficher cette liste.","Grant access to display this list."));Ui.button(this,root,t("Autoriser","Allow"),()->requestPermissions(new String[]{perm},14));return;
        }
        EditText search=new EditText(this);search.setSingleLine();search.setTextColor(Ui.TEXT);search.setHintTextColor(Ui.MUTED);search.setHint(t("Rechercher un nom ou numéro","Search name or number"));root.addView(search);LinearLayout entries=Ui.column(this);root.addView(entries);
        Uri uri=history?CallLog.Calls.CONTENT_URI:ContactsContract.CommonDataKinds.Phone.CONTENT_URI;
        String name=history?CallLog.Calls.CACHED_NAME:ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME;
        String num=history?CallLog.Calls.NUMBER:ContactsContract.CommonDataKinds.Phone.NUMBER;
        try(Cursor c=getContentResolver().query(uri,new String[]{name,num},null,null,history?CallLog.Calls.DATE+" DESC":name+" ASC")){
            int count=0;while(c!=null&&c.moveToNext()&&count++<500){String label=c.getString(0),n=c.getString(1);if(n==null)continue;LinearLayout item=Ui.card(this,entries);String display=label==null||label.isEmpty()?n:label;Ui.label(this,item,display,17);if(!display.equals(n))Ui.caption(this,item,n);item.setTag((display+" "+n).toLowerCase(Locale.ROOT));Ui.surface(this,item,Ui.PANEL,20);item.setFocusable(true);item.setOnClickListener(v->{draft=n;home();});}if(entries.getChildCount()==0)Ui.caption(this,entries,t("Aucun résultat","No entries"));search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int co,int a){}public void afterTextChanged(android.text.Editable e){}public void onTextChanged(CharSequence s,int st,int before,int count){String q=s.toString().toLowerCase(Locale.ROOT);for(int i=0;i<entries.getChildCount();i++){android.view.View v=entries.getChildAt(i);v.setVisibility(v.getTag()==null||v.getTag().toString().contains(q)?android.view.View.VISIBLE:android.view.View.GONE);}}});
        }catch(SecurityException e){Ui.label(this,root,t("Autorisation refusée","Permission denied"),16);}
        catch(RuntimeException e){Ui.label(this,root,t("Accès indisponible","Access unavailable"),16);}
    }
    void shield(){
        page(3,"ATOMIC Shield");SharedPreferences p=getSharedPreferences("shield",MODE_PRIVATE);LinearLayout state=Ui.card(this,root);Ui.title(this,state,role(RoleManager.ROLE_CALL_SCREENING)&&p.getBoolean("enabled",false)?t("Protection active","Protection active"):t("Protection inactive","Protection inactive"));Ui.caption(this,state,t("Filtrage local • aucune donnée envoyée","Local screening • no data sent"));
        Ui.button(this,root,t("Activer le rôle de filtrage","Enable screening role"),()->requestRole(RoleManager.ROLE_CALL_SCREENING));
        Switch enabled=new Switch(this);enabled.setText(t("Filtrage local","Local screening"));enabled.setChecked(p.getBoolean("enabled",false));root.addView(enabled);enabled.setOnCheckedChangeListener((v,b)->{p.edit().putBoolean("enabled",b).apply();shield();});
        Switch prefixes=new Switch(this);prefixes.setText(t("Bloquer les préfixes automatisés FR","Block French automated prefixes"));prefixes.setChecked(p.getBoolean("prefixes",false));root.addView(prefixes);prefixes.setOnCheckedChangeListener((v,b)->p.edit().putBoolean("prefixes",b).apply());
        Ui.label(this,root,t("Ces préfixes peuvent aussi correspondre à des appels légitimes. Désactivé par défaut.","These prefixes may include legitimate calls. Off by default."),14);
        EditText entry=new EditText(this);entry.setInputType(android.text.InputType.TYPE_CLASS_PHONE);entry.setHint(t("Numéro à bloquer","Number to block"));root.addView(entry);
        Ui.button(this,root,t("Ajouter à la liste noire","Add to block list"),()->{String n=ShieldRules.normalize(entry.getText().toString());if(n.length()<7){Ui.toast(this,t("Numéro invalide","Invalid number"));return;}Set<String>s=new HashSet<>(p.getStringSet("blocked",Collections.emptySet()));s.add(n);p.edit().putStringSet("blocked",s).apply();shield();});
        for(String n:new TreeSet<>(p.getStringSet("blocked",Collections.emptySet())))Ui.button(this,root,n+"  ×",()->new AlertDialog.Builder(this).setMessage(t("Débloquer ce numéro ?","Unblock this number?")).setNegativeButton(t("Annuler","Cancel"),null).setPositiveButton("OK",(d,w)->{Set<String>s=new HashSet<>(p.getStringSet("blocked",Collections.emptySet()));s.remove(n);p.edit().putStringSet("blocked",s).apply();shield();}).show());
        Ui.button(this,root,t("Retour","Back"),this::home);
    }
    @Override public void onBackPressed(){if(setupMode){if(!waiting)advanceSetup();}else if(tab!=0)home();else super.onBackPressed();}
}