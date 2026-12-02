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
    EditText number; LinearLayout root,suggestions; HorizontalScrollView suggestionScroll; final java.util.concurrent.ExecutorService contactsWorker=java.util.concurrent.Executors.newSingleThreadExecutor(); List<DialEntry> dialEntries=Collections.emptyList(); String draft=""; int tab=0,step=0,historyFilter=0; boolean favoriteOnly=false; boolean setupMode=false,waiting=false,roleDenied=false; String requestedRole;
    boolean readinessPage;
    RecentCallsView recentsView;
    ContactsView contactsView;
    String pendingRecordingExport;
    boolean recordingExportBusy;
    final AppUpdates updates=new AppUpdates(this);
    PhoneAccountHandle selectedLine; boolean explicitLine=false; Button lineButton;
    String t(String f,String e){return Ui.t(f,e);}
    TelecomManager telecom(){return getSystemService(TelecomManager.class);}
    boolean allowed(String p){return checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED;}
    boolean role(String r){RoleManager m=getSystemService(RoleManager.class);return m.isRoleAvailable(r)&&m.isRoleHeld(r);}
    void requestRole(String r){RoleManager m=getSystemService(RoleManager.class);if(m.isRoleAvailable(r)&&!m.isRoleHeld(r)){requestedRole=r;try{startActivityForResult(m.createRequestRoleIntent(r),11);}catch(RuntimeException e){roleHelp();}}else Ui.toast(this,t("Rôle déjà actif ou indisponible","Role active or unavailable"));}
    void appInfo(){try{startActivityForResult(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())),24);}catch(RuntimeException e){Ui.toast(this,t("Ouvrez Paramètres Android > Applications > ATOMIC Phone.","Open Android Settings > Apps > ATOMIC Phone."));}}
    String restrictedHelp(){return t("Android peut refuser un rôle sensible aux applications installées par APK. Si vous faites confiance à cette version de test, ouvrez la fiche de l’application, puis le menu ⋮ et « Autoriser les paramètres restreints » si disponible. Revenez ensuite et réessayez. Vous pouvez aussi continuer sans ce rôle.","Android may deny sensitive roles to sideloaded APKs. If you trust this test build, open App info, then the ⋮ menu and Allow restricted settings if available. Return and retry. You may also continue without this role.");}
    void roleHelp(){new AlertDialog.Builder(this).setTitle(t("Rôle non accordé","Role not granted")).setMessage(restrictedHelp()).setPositiveButton(t("Fiche de l’application","App info"),(d,w)->appInfo()).setNegativeButton(t("Fermer","Close"),null).show();}
    @Override public void onCreate(Bundle b){super.onCreate(b);rikka.shizuku.Shizuku.addRequestPermissionResultListener(soundPermission);AtomicInCallService.ensureChannels(this);if(b!=null){draft=b.getString("draft","");tab=b.getInt("tab");step=b.getInt("step");setupMode=b.getBoolean("setup");waiting=b.getBoolean("waiting");roleDenied=b.getBoolean("roleDenied");requestedRole=b.getString("requestedRole");pendingRecordingExport=b.getString("recordingExport");selectedLine=b.getParcelable("selectedLine");explicitLine=b.getBoolean("explicitLine");}else {tab=Ui.appearance(this).getInt("start",0);readIntent(getIntent());}if(setupMode)setup();else if(!getSharedPreferences("setup",MODE_PRIVATE).getBoolean("seen",false))beginSetup();else showTab(tab);}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("draft",draft);b.putInt("tab",tab);b.putInt("step",step);b.putBoolean("setup",setupMode);b.putBoolean("waiting",waiting);b.putBoolean("roleDenied",roleDenied);b.putString("requestedRole",requestedRole);b.putString("recordingExport",pendingRecordingExport);b.putParcelable("selectedLine",selectedLine);b.putBoolean("explicitLine",explicitLine);}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);readIntent(i);if(!setupMode)showTab(tab);}
    void readIntent(Intent i){if(i!=null&&i.getBooleanExtra("showRecents",false)){tab=1;i.removeExtra("showRecents");return;}if(i!=null&&i.getData()!=null&&"tel".equals(i.getData().getScheme())){draft=i.getData().getSchemeSpecificPart();tab=0;}}
    void showTab(int n){stopPlayback();tab=n;switch(n){case 1:showRecords(true);break;case 2:showRecords(false);break;case 3:shield();break;case 4:settings();break;default:home();}}
    void page(int selected,String title){
        readinessPage=false;tab=selected;getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_UNSPECIFIED|android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);LinearLayout frame=Ui.frame(this);
        LinearLayout header=Ui.row(this);header.setPadding(Ui.dp(this,16),Ui.dp(this,4),Ui.dp(this,16),Ui.dp(this,4));frame.addView(header);
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.ic_atomic_phone);header.addView(logo,new LinearLayout.LayoutParams(Ui.dp(this,28),Ui.dp(this,28)));
        TextView heading=Ui.text(this,title,20,Ui.TEXT,true);heading.setPadding(Ui.dp(this,10),0,0,0);header.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        recentsView=null;contactsView=null;
        if(!title.equals(t("Configuration des appels","Call setup"))&&role(RoleManager.ROLE_DIALER)&&!missingCallChecks().isEmpty()){
            TextView warning=Ui.text(this,t("⚠ Réception des appels non sécurisée — configurer","⚠ Incoming calls not ready — configure"),13,0xffffffff,true);
            warning.setBackground(Ui.shape(this,0xff82521a,8));warning.setPadding(Ui.dp(this,12),Ui.dp(this,9),Ui.dp(this,12),Ui.dp(this,9));
            frame.addView(warning,new LinearLayout.LayoutParams(-1,-2));warning.setFocusable(true);warning.setOnClickListener(v->callReadiness());
        }
        if(selected==1||selected==2){root=Ui.column(this);int p=Ui.dp(this,12);root.setPadding(p,Ui.dp(this,6),p,0);frame.addView(root,new LinearLayout.LayoutParams(-1,0,1));}
        else root=Ui.content(this,frame);
        LinearLayout nav=Ui.row(this);nav.setBackgroundColor(Ui.PANEL);nav.setPadding(Ui.dp(this,3),Ui.dp(this,5),Ui.dp(this,3),Ui.dp(this,5));frame.addView(nav);
        String[] names={t("Clavier","Dial"),t("Récents","Recents"),t("Contacts","Contacts"),"Shield",t("Réglages","Settings")};
        for(int i=0;i<names.length;i++){final int index=i;LinearLayout item=Ui.column(this);item.setGravity(android.view.Gravity.CENTER);if(i==selected)item.setBackground(Ui.shape(this,Ui.mix(Ui.PANEL,Ui.BLUE),Ui.rounding));nav.addView(item,new LinearLayout.LayoutParams(0,Ui.dp(this,58),1));android.view.View icon=Ui.navIcon(this,i,i==selected?Ui.foreground(Ui.mix(Ui.PANEL,Ui.BLUE)):Ui.foreground(Ui.PANEL));item.addView(icon,new LinearLayout.LayoutParams(Ui.dp(this,23),Ui.dp(this,23)));TextView label=Ui.text(this,names[i],10,i==selected?Ui.foreground(Ui.mix(Ui.PANEL,Ui.BLUE)):Ui.foreground(Ui.PANEL),i==selected);Ui.center(label);item.addView(label);item.setContentDescription(names[i]);item.setFocusable(true);item.setOnClickListener(v->showTab(index));}
    }
    void home(){
        page(0,t("Clavier","Dial pad"));
        root.setFocusableInTouchMode(true);root.requestFocus();
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        android.view.inputmethod.InputMethodManager ime=getSystemService(android.view.inputmethod.InputMethodManager.class);if(ime!=null)ime.hideSoftInputFromWindow(root.getWindowToken(),0);
        if(!role(RoleManager.ROLE_DIALER)){LinearLayout card=Ui.card(this,root);Ui.caption(this,card,t("ATOMIC Phone n’est pas votre téléphone par défaut.","ATOMIC Phone is not your default dialer."));Ui.action(this,card,t("Configurer","Set up"),Ui.BLUE,Ui.foreground(Ui.BLUE),this::beginSetup);}
        number=new EditText(this){
            @Override public boolean onCheckIsTextEditor(){return false;}
            @Override public android.view.inputmethod.InputConnection onCreateInputConnection(android.view.inputmethod.EditorInfo outAttrs){return null;}
        };number.setSingleLine();number.setInputType(android.text.InputType.TYPE_CLASS_PHONE);number.setShowSoftInputOnFocus(false);number.setOnFocusChangeListener((v,focused)->{if(focused){android.view.inputmethod.InputMethodManager manager=getSystemService(android.view.inputmethod.InputMethodManager.class);if(manager!=null)manager.hideSoftInputFromWindow(v.getWindowToken(),0);}});number.setTextColor(Ui.TEXT);number.setHintTextColor(Ui.MUTED);number.setTextSize(29*Ui.scale);number.setGravity(android.view.Gravity.CENTER);number.setBackground(null);number.setHint(t("Composer un numéro","Enter number"));number.setText(draft);number.setSelection(number.length());root.addView(number,new LinearLayout.LayoutParams(-1,Ui.dp(this,62)));
        number.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){draft=s.toString();updateSuggestions();}public void afterTextChanged(android.text.Editable e){}});
        suggestionScroll=new HorizontalScrollView(this);suggestionScroll.setHorizontalScrollBarEnabled(false);suggestionScroll.setFillViewport(false);suggestionScroll.setFocusable(false);
        suggestions=Ui.row(this);suggestionScroll.addView(suggestions,new HorizontalScrollView.LayoutParams(-2,-1));root.addView(suggestionScroll,new LinearLayout.LayoutParams(-1,Ui.dp(this,52)));loadSuggestions(number);updateSuggestions();
        String[] keys={"1","2","3","4","5","6","7","8","9","*","0","#"};String[] letters={"","ABC","DEF","GHI","JKL","MNO","PQRS","TUV","WXYZ","","+",""};
        for(int row=0;row<4;row++){LinearLayout line=Ui.row(this);root.addView(line);for(int col=0;col<3;col++){final String k=keys[row*3+col];LinearLayout key=Ui.key(this,line,k,letters[row*3+col],()->insert(k));if(k.equals("0"))key.setOnLongClickListener(v->{insert("+");return true;});}}
        Ui.gap(this,root,8);LinearLayout actions=Ui.row(this);root.addView(actions);Button back=Ui.button(this,actions,"⌫",()->{int a=number.getSelectionStart(),b=number.getSelectionEnd();if(a<0||b<0){a=number.length();b=a;}int lo=Math.min(a,b),hi=Math.max(a,b);if(lo!=hi)number.getText().delete(lo,hi);else if(lo>0)number.getText().delete(lo-1,lo);});back.setContentDescription(t("Effacer un chiffre","Delete digit"));back.setOnLongClickListener(v->{number.setText("");return true;});Ui.weight(back);
        Button call=Ui.action(this,actions,t("Appeler","Call"),Ui.GREEN,Ui.foreground(Ui.GREEN),this::chooseLine);android.graphics.drawable.Drawable phone=getDrawable(R.drawable.ic_call_notification);if(phone!=null){phone=phone.mutate();phone.setTint(Ui.foreground(Ui.GREEN));call.setCompoundDrawablesRelativeWithIntrinsicBounds(phone,null,null,null);call.setCompoundDrawablePadding(Ui.dp(this,4));}Ui.weight(call);LinearLayout.LayoutParams cp=(LinearLayout.LayoutParams)call.getLayoutParams();cp.weight=2;call.setLayoutParams(cp);
        lineButton=Ui.button(this,root,t("Choisir la ligne","Choose line"),this::cycleLine);
        refreshLineButton();
        LinearLayout shortcuts=Ui.row(this);root.addView(shortcuts);
        Ui.weight(Ui.button(this,shortcuts,t("★ Favoris","★ Favorites"),()->{favoriteOnly=true;showRecords(false);}));
        Ui.weight(Ui.button(this,shortcuts,t("Ajouter un contact","Add contact"),()->{String n=number.getText().toString().trim();if(n.isEmpty())return;try{startActivity(new Intent(Intent.ACTION_INSERT,ContactsContract.Contacts.CONTENT_URI).putExtra(ContactsContract.Intents.Insert.PHONE,n));}catch(RuntimeException e){Ui.toast(this,t("Application Contacts indisponible","Contacts app unavailable"));}}));
    }
    static final class DialEntry{
        final String name,number,digits,keys,identity;
        DialEntry(String n,String p){name=n;number=p;digits=DialSearch.digits(p);keys=DialSearch.t9(n);identity=DialSearch.identity(p);}
    }
    void loadSuggestions(EditText field){
        if(checkSelfPermission(Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED){dialEntries=Collections.emptyList();return;}
        contactsWorker.execute(()->{
            ArrayList<DialEntry> entries=new ArrayList<>();HashSet<String> seen=new HashSet<>();
            if(checkSelfPermission(Manifest.permission.READ_CONTACTS)==PackageManager.PERMISSION_GRANTED){
                try(Cursor c=getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,new String[]{ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,ContactsContract.CommonDataKinds.Phone.NUMBER},null,null,null)){
                    while(c!=null&&c.moveToNext()&&entries.size()<2000){String n=c.getString(0),p=c.getString(1);if(p==null)continue;String identity=DialSearch.identity(p);if(identity.isEmpty()||!seen.add(identity))continue;entries.add(new DialEntry(n==null?p:n,p));}
                }catch(SecurityException ignored){}catch(RuntimeException ignored){}
            }
            runOnUiThread(()->{if(!isDestroyed()&&number==field&&tab==0&&!setupMode){dialEntries=entries;updateSuggestions();}});
        });
    }
    void updateSuggestions(){
        if(suggestions==null||tab!=0||setupMode)return;
        suggestions.removeAllViews();String q=DialSearch.digits(draft);String identity=DialSearch.identity(draft);int found=0;
        if(Advanced.suggestions(this)&&q.length()>=2&&draft.matches("[0-9+ .()-]+")&&checkSelfPermission(Manifest.permission.READ_CONTACTS)==PackageManager.PERMISSION_GRANTED){
            for(DialEntry e:dialEntries){
                if(e.identity.equals(identity)||!DialSearch.matchesEither(q,e.digits,e.identity,e.keys))continue;
                TextView chip=Ui.text(this,e.name+" · "+e.number,12,Ui.foreground(Ui.PANEL),false);
                chip.setSingleLine();chip.setEllipsize(android.text.TextUtils.TruncateAt.END);chip.setGravity(android.view.Gravity.CENTER_VERTICAL);chip.setPadding(Ui.dp(this,12),0,Ui.dp(this,12),0);chip.setMaxWidth(Ui.dp(this,280));Ui.surface(this,chip,Ui.PANEL,Ui.rounding);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,Ui.dp(this,48));lp.setMargins(0,0,Ui.dp(this,8),0);suggestions.addView(chip,lp);chip.setFocusable(true);chip.setOnClickListener(v->{number.setText(e.number);number.setSelection(number.length());});if(++found==5)break;
            }
        }
        String publicName=Advanced.lookup(this,draft);if(publicName!=null){TextView known=Ui.text(this,publicName,14,Ui.foreground(Ui.PANEL),true);known.setSingleLine(true);known.setGravity(android.view.Gravity.CENTER_VERTICAL);known.setPadding(Ui.dp(this,12),0,Ui.dp(this,12),0);Ui.surface(this,known,Ui.PANEL,Ui.rounding);suggestions.removeAllViews();suggestions.addView(known,new LinearLayout.LayoutParams(-2,Ui.dp(this,48)));found=1;}
        if(found==0){TextView hint=Ui.text(this,q.length()<2?t("Suggestions de contacts","Contact suggestions"):t("Aucune suggestion","No suggestions"),12,Ui.MUTED,false);hint.setSingleLine();hint.setGravity(android.view.Gravity.CENTER_VERTICAL);suggestions.addView(hint,new LinearLayout.LayoutParams(-2,-1));}
        if(suggestionScroll!=null)suggestionScroll.scrollTo(0,0);
    }
    final rikka.shizuku.Shizuku.OnRequestPermissionResultListener soundPermission=(code,result)->{if(code==903&&!isFinishing()&&!isDestroyed()&&tab==4&&!setupMode)advancedSettings();};
    @Override protected void onDestroy(){updates.close();rikka.shizuku.Shizuku.removeRequestPermissionResultListener(soundPermission);contactsWorker.shutdownNow();stopPlayback();super.onDestroy();}
    void insert(String s){int a=number.getSelectionStart(),b=number.getSelectionEnd();if(a<0||b<0){a=number.length();b=a;}number.getText().replace(Math.min(a,b),Math.max(a,b),s);}
    void beginSetup(){setupMode=true;step=0;waiting=false;roleDenied=false;setup();}
    void setup(){
        root=Ui.root(this);Ui.gap(this,root,18);ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.ic_atomic_phone);LinearLayout.LayoutParams il=new LinearLayout.LayoutParams(Ui.dp(this,82),Ui.dp(this,82));il.gravity=android.view.Gravity.CENTER;root.addView(logo,il);Ui.title(this,root,t("Bienvenue dans ATOMIC Phone","Welcome to ATOMIC Phone"));Ui.caption(this,root,t("Configuration initiale • étape ","Initial setup • step ")+(step+1)+"/4");
        String[] titles={t("Téléphone par défaut","Default phone"),t("Autorisations essentielles","Essential permissions"),t("Protection antispam","Spam protection"),t("Écran des appels entrants","Incoming call screen")};
        String[] desc={t("Autorisez ATOMIC Phone à gérer les appels. Cette version est expérimentale : utilisez un appareil de test.","Allow ATOMIC Phone to handle calls. This build is experimental: use a test device."),t("Téléphone, lignes SIM/eSIM, contacts, historique si le rôle Téléphone est actif et notifications. Chaque autorisation peut être refusée.","Phone, SIM/eSIM, contacts, call history if default dialer, and notifications. Each permission can be declined."),t("Autorisez Android à transmettre les appels éligibles à ATOMIC Shield. Le blocage reste désactivé jusqu’à votre choix.","Allow Android to pass eligible calls to ATOMIC Shield. Blocking stays off until enabled."),t("Autorisez l’affichage des appels entrants sur l’écran verrouillé si Android le demande.","Allow incoming calls on the lock screen if Android requires it.")};
        LinearLayout card=Ui.card(this,root);Ui.title(this,card,titles[step]);Ui.label(this,card,desc[step],16);
        if(roleDenied&&(step==0||step==2)){LinearLayout help=Ui.card(this,root);Ui.title(this,help,t("Rôle non accordé","Role not granted"));Ui.label(this,help,restrictedHelp(),14);Ui.button(this,help,t("Ouvrir la fiche de l’application","Open app info"),this::appInfo);}
        Ui.action(this,root,roleDenied?t("Réessayer","Retry"):t("Autoriser / continuer","Allow / continue"),Ui.BLUE,Ui.foreground(Ui.BLUE),this::setupRequest);Ui.button(this,root,t("Plus tard","Not now"),()->{if(!waiting)advanceSetup();});
        Ui.caption(this,root,t("Modifiable dans Réglages. Le microphone ne sera demandé qu’au moment d’utiliser REC sur un appareil compatible.","Change in Settings. Microphone permission is only requested when using REC on a compatible device."));
    }
    void setupRequest(){
        if(waiting)return;
        if(step==0||step==2){
            String r=step==0?RoleManager.ROLE_DIALER:RoleManager.ROLE_CALL_SCREENING;RoleManager rm=getSystemService(RoleManager.class);
            if(!rm.isRoleAvailable(r)||rm.isRoleHeld(r)){advanceSetup();return;}
            try{waiting=true;startActivityForResult(rm.createRequestRoleIntent(r),21);}catch(RuntimeException e){waiting=false;roleDenied=true;setup();}
        }else if(step==1){
            ArrayList<String> p=new ArrayList<>();for(String x:new String[]{Manifest.permission.CALL_PHONE,Manifest.permission.READ_PHONE_STATE,Manifest.permission.READ_CONTACTS})if(!allowed(x))p.add(x);if(role(RoleManager.ROLE_DIALER)&&!allowed(Manifest.permission.READ_CALL_LOG))p.add(Manifest.permission.READ_CALL_LOG);if(Build.VERSION.SDK_INT>=33&&!allowed(Manifest.permission.POST_NOTIFICATIONS))p.add(Manifest.permission.POST_NOTIFICATIONS);
            if(p.isEmpty()){advanceSetup();return;}waiting=true;requestPermissions(p.toArray(new String[0]),22);
        }else if(Build.VERSION.SDK_INT>=34&&!getSystemService(NotificationManager.class).canUseFullScreenIntent()){
            try{waiting=true;startActivityForResult(new Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,Uri.parse("package:"+getPackageName())),23);}catch(RuntimeException e){waiting=false;advanceSetup();}
        }else advanceSetup();
    }
    void advanceSetup(){waiting=false;roleDenied=false;if(++step>=4){setupMode=false;getSharedPreferences("setup",MODE_PRIVATE).edit().putBoolean("seen",true).apply();if(missingCallChecks().isEmpty())home();else callReadiness();}else setup();}
    @Override protected void onActivityResult(int req,int result,Intent data){
        super.onActivityResult(req,result,data);
        if(req==95){if(!setupMode)callReadiness();return;}
        if(req==92){String name=pendingRecordingExport;pendingRecordingExport=null;if(result==RESULT_OK&&data!=null&&data.getData()!=null&&name!=null)exportRecording(name,data.getData());return;}
        if(req==904){updates.returnFromPermission();return;}
        if(req==91){if(result==RESULT_OK&&data!=null&&data.getData()!=null)importSound(data.getData());else if(!setupMode)manageSounds();return;}
        if(setupMode&&req==21){waiting=false;String r=step==0?RoleManager.ROLE_DIALER:RoleManager.ROLE_CALL_SCREENING;if(role(r))advanceSetup();else{roleDenied=true;setup();}}
        else if(setupMode&&req==23)advanceSetup();
        else if(req==24){if(setupMode)setup();else showTab(tab);}
        else if(req==11&&!setupMode){showTab(tab);if(requestedRole!=null&&!role(requestedRole))roleHelp();requestedRole=null;}
    }
    @Override public void onRequestPermissionsResult(int req,String[] p,int[] grants){super.onRequestPermissionsResult(req,p,grants);if(req==95&&!setupMode){callReadiness();return;}if(req==22&&setupMode)advanceSetup();else if((req==14||req==12||req==81)&&!setupMode)showTab(tab);else if(req==13&&!setupMode){refreshLineButton();Ui.toast(this,t("Choisissez la ligne ou appuyez sur Appeler.","Choose the line or tap Call."));}}
    LinearLayout section(String title){LinearLayout l=Ui.card(this,root);TextView v=Ui.text(this,title,13,Ui.foreground(Ui.PANEL),true);v.setPadding(Ui.dp(this,4),Ui.dp(this,4),0,Ui.dp(this,8));l.addView(v);return l;}
    void settingRow(LinearLayout parent,int icon,String title,String subtitle,Runnable action){
        LinearLayout row=Ui.row(this);row.setPadding(Ui.dp(this,6),Ui.dp(this,10),Ui.dp(this,4),Ui.dp(this,10));row.setMinimumHeight(Ui.dp(this,56));int fg=Ui.foreground(Ui.PANEL);
        row.addView(CallDesign.icon(this,icon,fg),new LinearLayout.LayoutParams(Ui.dp(this,24),Ui.dp(this,24)));
        LinearLayout text=Ui.column(this);text.setPadding(Ui.dp(this,12),0,Ui.dp(this,8),0);row.addView(text,new LinearLayout.LayoutParams(0,-2,1));text.addView(Ui.text(this,title,15,fg,true));if(subtitle!=null&&!subtitle.isEmpty())text.addView(Ui.text(this,subtitle,12,fg,false));
        TextView chevron=Ui.text(this,"›",24,fg,false);row.addView(chevron);Ui.surface(this,row,Ui.PANEL,12);parent.addView(row,new LinearLayout.LayoutParams(-1,-2));row.setFocusable(true);row.setOnClickListener(v->action.run());
        android.view.View divider=new android.view.View(this);divider.setBackgroundColor(Ui.mix(Ui.PANEL,fg));parent.addView(divider,new LinearLayout.LayoutParams(-1,Ui.dp(this,1)));
    }
    String active(boolean b){return b?t("Actif","Active"):t("Inactif","Inactive");}
    void settings(){page(4,t("Réglages","Settings"));
        LinearLayout c=section(t("INTÉGRATION ANDROID","ANDROID INTEGRATION"));
        settingRow(c,CallDesign.SHIELD,t("Configuration des appels","Call setup"),missingCallChecks().isEmpty()?t("Contrôles essentiels validés","Essential checks passed"):missingCallChecks().size()+" "+t("contrôle(s) à corriger","check(s) to fix"),this::callReadiness);
        settingRow(c,CallDesign.DEFAULT_LINE,t("Téléphone par défaut","Default phone"),active(role(RoleManager.ROLE_DIALER)),()->requestRole(RoleManager.ROLE_DIALER));
        settingRow(c,CallDesign.SHIELD,t("Filtrage d’appels","Call screening"),active(role(RoleManager.ROLE_CALL_SCREENING)),()->requestRole(RoleManager.ROLE_CALL_SCREENING));
        settingRow(c,CallDesign.BELL,t("Notifications d’appels","Call notifications"),notificationStatus(),this::notificationSettings);
        settingRow(c,CallDesign.BELL,t("Canal des appels entrants","Incoming call channel"),t("Priorité élevée • affichage écran verrouillé","High priority • lock-screen display"),()->{
            try{startActivityForResult(new Intent(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName())
                .putExtra(android.provider.Settings.EXTRA_CHANNEL_ID,AtomicInCallService.CHANNEL),24);}catch(RuntimeException e){notificationSettings();}
        });
        if(Build.VERSION.SDK_INT>=34)settingRow(c,CallDesign.LOCK,t("Appels sur écran verrouillé","Lock-screen calls"),getSystemService(NotificationManager.class).canUseFullScreenIntent()?t("Autorisé","Allowed"):t("À autoriser","Allow access"),()->{try{startActivityForResult(new Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,Uri.parse("package:"+getPackageName())),24);}catch(RuntimeException e){appInfo();}});
        settingRow(c,CallDesign.WIZARD,t("Assistant de configuration","Setup assistant"),t("Rôles et autorisations","Roles and permissions"),this::beginSetup);
        settingRow(c,CallDesign.SHIELD,t("Autorisations Android","Android permissions"),t("Contacts, historique, téléphone","Contacts, history, phone"),()->{ArrayList<String> p=new ArrayList<>(Arrays.asList(Manifest.permission.CALL_PHONE,Manifest.permission.READ_PHONE_STATE,Manifest.permission.READ_CONTACTS));if(role(RoleManager.ROLE_DIALER))p.add(Manifest.permission.READ_CALL_LOG);if(Build.VERSION.SDK_INT>=33)p.add(Manifest.permission.POST_NOTIFICATIONS);requestPermissions(p.toArray(new String[0]),12);});
        settingRow(c,CallDesign.INFO,t("Fiche Android de l’application","Android app info"),"",this::appInfo);
        LinearLayout design=section(t("APPARENCE","APPEARANCE"));settingRow(design,CallDesign.PALETTE,t("Personnaliser le design","Customize design"),t("Thèmes, couleurs et disposition","Themes, colors and layout"),this::appearance);
        LinearLayout advanced=section(t("FONCTIONS AVANCÉES","ADVANCED FEATURES"));settingRow(advanced,CallDesign.SLIDERS,t("Fonctions avancées","Advanced features"),t("Soundboard, annuaire public et suggestions","Soundboard, public directory and suggestions"),this::advancedSettings);
        LinearLayout comfort=section(t("CONFORT D’APPEL","CALL COMFORT"));
        SharedPreferences conveniences=getSharedPreferences("convenience",MODE_PRIVATE);
        switchRow(comfort,t("Vibrer au décroché","Vibrate on answer"),t("Vibration courte quand un appel sortant est connecté","Short vibration when an outgoing call connects"),conveniences.getBoolean("answer_vibration",false),v->conveniences.edit().putBoolean("answer_vibration",v).apply());
        settingRow(comfort,CallDesign.INFO,t("Diagnostic ATOMIC / Shizuku","ATOMIC / Shizuku diagnostics"),t("Autorisations, batterie et moteurs audio","Permissions, battery and audio engines"),this::diagnostics);
        LinearLayout rec=section("ATOMIC RECORDER");settingRow(rec,CallDesign.RECORD,t("Mes enregistrements","My recordings"),PrivilegedRecorder.ready()?t("Shizuku autorisé • capture à tester","Shizuku authorized • capture untested"):Recorder.supported(this)?t("Capture privilégiée à tester","Privileged capture untested"):t("Activez Shizuku pour essayer REC","Enable Shizuku to try REC"),this::recordings);
        LinearLayout updateGroup=section(t("MISES À JOUR","UPDATES"));
        settingRow(updateGroup,CallDesign.RESET,t("Rechercher une mise à jour","Check for updates"),updates.currentLabel(),()->updates.check(true));
        switchRow(updateGroup,t("Recherche automatique","Automatic checks"),t("Une fois par jour à l’ouverture","Once a day when opened"),updates.automatic(),updates::setAutomatic);
        Ui.caption(this,root,"ATOMIC Phone "+updates.versionName()+" • JB Atomic Industries");Ui.caption(this,root,t("Version expérimentale. Gardez le téléphone système disponible.","Experimental build. Keep the stock dialer available."));
    }
    List<PhoneReadiness.Check> missingCallChecks(){
        NotificationChannel incoming=getSystemService(NotificationManager.class).getNotificationChannel(AtomicInCallService.CHANNEL);
        return PhoneReadiness.missing(role(RoleManager.ROLE_DIALER),allowed(Manifest.permission.CALL_PHONE),allowed(Manifest.permission.READ_PHONE_STATE),
            AtomicInCallService.canNotify(this),incoming!=null&&incoming.getImportance()>=NotificationManager.IMPORTANCE_HIGH,
            AtomicInCallService.fullScreenAllowed(this));
    }
    boolean batteryExempt(){
        PowerManager manager=getSystemService(PowerManager.class);
        return manager!=null&&manager.isIgnoringBatteryOptimizations(getPackageName());
    }
    String readinessTitle(PhoneReadiness.Check check){
        switch(check){
            case DIALER:return t("Téléphone par défaut","Default phone");
            case CALL:return t("Autorisation téléphone","Phone permission");
            case SIM:return t("Accès aux lignes SIM/eSIM","SIM/eSIM access");
            case NOTIFICATIONS:return t("Notifications d’appels","Call notifications");
            case CHANNEL:return t("Canal des appels entrants","Incoming call channel");
            case FULL_SCREEN:return t("Appels sur écran verrouillé","Lock-screen calls");
            default:return check.name();
        }
    }
    void openCallSetting(Intent intent){
        try{startActivityForResult(intent,95);}
        catch(RuntimeException e){try{startActivityForResult(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())),95);}
            catch(RuntimeException ignored){Ui.toast(this,t("Ouvrez les paramètres Android manuellement.","Open Android settings manually."));}}
    }
    void fixCallCheck(PhoneReadiness.Check check){
        switch(check){
            case DIALER:
                RoleManager rm=getSystemService(RoleManager.class);
                if(rm.isRoleAvailable(RoleManager.ROLE_DIALER)&&!role(RoleManager.ROLE_DIALER))openCallSetting(rm.createRequestRoleIntent(RoleManager.ROLE_DIALER));
                else openCallSetting(new Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));
                break;
            case CALL:case SIM:
                String permission=check==PhoneReadiness.Check.CALL?Manifest.permission.CALL_PHONE:Manifest.permission.READ_PHONE_STATE;
                if(!allowed(permission)&&!getSharedPreferences("readiness",0).getBoolean(permission,false)){
                    getSharedPreferences("readiness",0).edit().putBoolean(permission,true).apply();
                    requestPermissions(new String[]{permission},95);
                }else if(!allowed(permission)&&shouldShowRequestPermissionRationale(permission))requestPermissions(new String[]{permission},95);
                else appInfo();
                break;
            case NOTIFICATIONS:
                if(Build.VERSION.SDK_INT>=33&&!allowed(Manifest.permission.POST_NOTIFICATIONS)&&(!getSharedPreferences("readiness",0).getBoolean("asked_notifications",false)||shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))){
                    getSharedPreferences("readiness",0).edit().putBoolean("asked_notifications",true).apply();
                    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},95);
                }else openCallSetting(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()));
                break;
            case CHANNEL:
                openCallSetting(new Intent(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()).putExtra(android.provider.Settings.EXTRA_CHANNEL_ID,AtomicInCallService.CHANNEL));break;
            case FULL_SCREEN:
                if(Build.VERSION.SDK_INT>=34)openCallSetting(new Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,Uri.parse("package:"+getPackageName())));
                break;
        }
    }
    void callReadiness(){
        page(4,t("Configuration des appels","Call setup"));readinessPage=true;
        List<PhoneReadiness.Check> missing=missingCallChecks();
        LinearLayout status=section(t("VÉRIFICATION OBLIGATOIRE","REQUIRED CHECKS"));
        Ui.label(this,status,missing.isEmpty()?t("Autorisations essentielles accordées","Essential permissions granted"):t("Configuration incomplète","Setup incomplete"),19);
        Ui.caption(this,status,missing.isEmpty()?t("Testez un appel avec l’écran éteint avant de vous fier à ATOMIC Phone.","Test a call with the screen off before relying on ATOMIC Phone."):t("Un appel peut sonner sans écran pour répondre. Corrigez les points manquants, puis testez la réception. En attendant, utilisez le téléphone système par défaut.","A call can ring without an answer screen. Fix missing checks and test incoming calls. Until then, use the system dialer as default."));
        if(!missing.isEmpty())Ui.action(this,status,t("Corriger : ","Fix: ")+readinessTitle(missing.get(0)),Ui.BLUE,Ui.foreground(Ui.BLUE),()->fixCallCheck(missing.get(0)));
        for(PhoneReadiness.Check check:PhoneReadiness.Check.values()){
            boolean ok=!missing.contains(check);
            settingRow(status,ok?CallDesign.SHIELD:CallDesign.INFO,readinessTitle(check),ok?t("Accordé","Granted"):t("À corriger • toucher pour ouvrir","Fix required • tap to open"),()->fixCallCheck(check));
        }
        LinearLayout optional=section(t("RECOMMANDÉ / FACULTATIF","RECOMMENDED / OPTIONAL"));
        settingRow(optional,CallDesign.INFO,t("Optimisation batterie","Battery optimization"),batteryExempt()?t("Exemption active","Exempt"):t("Exemption recommandée sur les appareils restrictifs","Exemption recommended on restrictive devices"),()->openCallSetting(new Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)));
        Ui.caption(this,optional,t("Dans Android, choisissez Toutes les applications → ATOMIC Phone → Ne pas optimiser si disponible. Vérifiez aussi l’affichage des notifications sur l’écran verrouillé.","In Android, choose All apps → ATOMIC Phone → Don't optimize if available. Also check lock-screen notification display."));
        settingRow(optional,CallDesign.PERSON,t("Contacts et historique","Contacts and history"),active(allowed(Manifest.permission.READ_CONTACTS)&&allowed(Manifest.permission.READ_CALL_LOG)),()->{ArrayList<String> permissions=new ArrayList<>();if(!allowed(Manifest.permission.READ_CONTACTS))permissions.add(Manifest.permission.READ_CONTACTS);if(role(RoleManager.ROLE_DIALER)&&!allowed(Manifest.permission.READ_CALL_LOG))permissions.add(Manifest.permission.READ_CALL_LOG);if(!permissions.isEmpty())requestPermissions(permissions.toArray(new String[0]),95);});
        settingRow(optional,CallDesign.SHIELD,"Shizuku",PrivilegedSound.status(),()->PrivilegedSound.setup(this));
        settingRow(optional,CallDesign.INFO,t("Ouvrir Shizuku","Open Shizuku"),t("Uniquement pour les fonctions audio avancées","For advanced audio features only"),()->PrivilegedSound.openManager(this));
        Ui.button(this,root,t("Vérifier de nouveau","Check again"),this::callReadiness);
        if(missing.isEmpty())Ui.action(this,root,t("Terminer","Done"),Ui.GREEN,Ui.foreground(Ui.GREEN),this::home);
        else{
            Ui.button(this,root,t("Choisir le téléphone système","Choose system dialer"),()->openCallSetting(new Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)));
            Ui.button(this,root,t("Réglages et mises à jour (mode limité)","Settings and updates (limited mode)"),this::settings);
        }
        Ui.caption(this,root,t("Android exige votre accord : aucune autorisation n’est accordée automatiquement. Les appels existants et les urgences ne sont jamais bloqués par ce contrôle.","Android requires your consent: permissions are never granted automatically. This check never blocks existing or emergency calls."));
    }
    void diagnostics(){
        page(4,t("Diagnostic ATOMIC","ATOMIC diagnostics"));
        LinearLayout card=section(t("ÉTAT DU TÉLÉPHONE","PHONE STATUS"));
        String[] checks=diagnosticLines();
        for(String line:checks)Ui.caption(this,card,line);
        settingRow(card,CallDesign.SHIELD,t("Configuration des appels","Call setup"),missingCallChecks().size()+" "+t("contrôle(s) manquant(s)","missing check(s)"),this::callReadiness);
        settingRow(card,CallDesign.SHIELD,t("Autoriser Shizuku","Authorize Shizuku"),PrivilegedSound.status(),()->PrivilegedSound.setup(this));
        settingRow(card,CallDesign.INFO,t("Ouvrir Shizuku","Open Shizuku"),"",()->PrivilegedSound.openManager(this));
        settingRow(card,CallDesign.BELL,t("Notifications Android","Android notifications"),notificationStatus(),this::notificationSettings);
        settingRow(card,CallDesign.INFO,t("Paramètres de l’application","App settings"),t("Batterie et autorisations","Battery and permissions"),this::appInfo);
        Ui.button(this,root,t("Actualiser","Refresh"),this::diagnostics);
        Ui.button(this,root,t("Copier le diagnostic","Copy diagnostics"),()->{
            getSystemService(android.content.ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("ATOMIC Phone",String.join("\n",diagnosticLines())));
            Ui.toast(this,t("Diagnostic copié (sans numéros ni contacts)","Diagnostics copied (no numbers or contacts)"));
        });
        Ui.caption(this,root,t("Les autorisations ne prouvent pas la compatibilité des moteurs audio. Aucun test d’appel ni changement système automatique.","Permissions do not establish audio-engine compatibility. No automatic call tests or system changes."));
        Ui.button(this,root,t("Retour","Back"),this::settings);
    }
    String[] diagnosticLines(){
        android.os.PowerManager pm=getSystemService(android.os.PowerManager.class);
        NotificationChannel incoming=getSystemService(NotificationManager.class).getNotificationChannel(AtomicInCallService.CHANNEL);
        int mode=Math.max(0,Math.min(PrivilegedSound.MODES.length-1,getSharedPreferences("sound_engine",0).getInt("mode",0)));
        return new String[]{
            "ATOMIC Phone "+updates.versionName()+" • Android "+Build.VERSION.RELEASE,
            Build.MANUFACTURER+" "+Build.MODEL,
            t("Téléphone par défaut : ","Default dialer: ")+active(role(RoleManager.ROLE_DIALER)),
            t("Filtrage Android : ","Call screening: ")+active(role(RoleManager.ROLE_CALL_SCREENING)),
            t("Contacts : ","Contacts: ")+active(allowed(Manifest.permission.READ_CONTACTS)),
            t("Historique : ","Call log: ")+active(allowed(Manifest.permission.READ_CALL_LOG)),
            t("Accès SIM : ","SIM access: ")+active(allowed(Manifest.permission.READ_PHONE_STATE)),
            t("Comptes d’appel disponibles : ","Available calling accounts: ")+availableLines().size(),
            t("Notifications : ","Notifications: ")+notificationStatus(),
            t("Priorité du canal entrant : ","Incoming channel importance: ")+(incoming==null?"—":incoming.getImportance()),
            t("Plein écran : ","Full screen: ")+active(AtomicInCallService.fullScreenAllowed(this)),
            t("Exemption optimisation batterie : ","Battery optimization exemption: ")+active(pm!=null&&pm.isIgnoringBatteryOptimizations(getPackageName())),
            t("Dernier appel entrant (trace locale) : ","Last incoming call (local trace): ")+"\n"+getSharedPreferences("incoming_diagnostic",MODE_PRIVATE).getString("events",t("Aucune trace enregistrée","No trace recorded")),
            t("Dernière création du service Telecom : ","Last Telecom service creation: ")+getSharedPreferences("incoming_diagnostic",0).getString("service_created","—"),
            t("Dernier appel transmis au service : ","Last call delivered to service: ")+getSharedPreferences("incoming_diagnostic",0).getString("last_delivery","—"),
            PrivilegedSound.status(),
            "Soundboard : "+PrivilegedSound.MODES[mode],
            "Recorder : "+(PrivilegedRecorder.ready()?t("Shizuku autorisé • compatibilité à tester","Shizuku authorized • compatibility untested"):t("Shizuku indisponible","Shizuku unavailable"))
        };
    }
    String noteFor(String raw){
        String n=ShieldRules.normalize(raw);
        return n.length()<7?"":getSharedPreferences("number_notes",MODE_PRIVATE).getString(n,"");
    }
    void editNote(String raw,Runnable changed){
        String n=ShieldRules.normalize(raw);
        if(n.length()<7){Ui.toast(this,t("Numéro non disponible","Number unavailable"));return;}
        EditText input=new EditText(this);input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);input.setMinLines(3);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(2000)});input.setText(noteFor(raw));
        new AlertDialog.Builder(this).setTitle(t("Note privée","Private note")).setView(input)
            .setMessage(t("Note locale associée à ce numéro. Vide = supprimer.","Local note for this number. Empty = remove."))
            .setPositiveButton(t("Enregistrer","Save"),(d,w)->{
                String value=input.getText().toString().trim();SharedPreferences.Editor editor=getSharedPreferences("number_notes",MODE_PRIVATE).edit();
                if(value.isEmpty())editor.remove(n);else editor.putString(n,value);editor.apply();if(changed!=null)changed.run();
            }).setNegativeButton(t("Annuler","Cancel"),null).show();
    }
    void advancedSettings(){
        page(4,t("Fonctions avancées","Advanced features"));SharedPreferences prefs=Advanced.prefs(this);LinearLayout group=section(t("MODULES FACULTATIFS","OPTIONAL MODULES"));
        switchRow(group,t("Identification des numéros publics","Public number identification"),t("Annuaire embarqué, sans connexion","Built-in directory, offline"),Advanced.directory(this),v->prefs.edit().putBoolean("directory",v).apply());
        switchRow(group,t("Suggestions T9","T9 suggestions"),t("Recherche de contacts pendant la saisie","Search contacts while dialing"),Advanced.suggestions(this),v->prefs.edit().putBoolean("suggestions",v).apply());
        switchRow(group,"Soundboard",t("Transmission audio privilégiée pendant un appel","Privileged audio transmission during calls"),Advanced.soundboard(this),v->{prefs.edit().putBoolean("soundboard",v).apply();advancedSettings();});
        if(Advanced.soundboard(this)){
            settingRow(group,CallDesign.SHIELD,t("Moteur audio privilégié","Privileged audio engine"),PrivilegedSound.status(),()->PrivilegedSound.setup(this));
            settingRow(group,CallDesign.INFO,t("Ouvrir Shizuku","Open Shizuku"),t("Démarrage et autorisation","Start and authorize"),()->PrivilegedSound.openManager(this));
            settingRow(group,CallDesign.PLUS,t("Gérer mes sons","Manage my sounds"),t("Importer ou supprimer des fichiers audio","Import or delete audio files"),this::manageSounds);
        }
        Ui.caption(this,root,t("Android 13+ : Shizuku (ADB) ou Root/Magisk via Shizuku/Sui. Aucun mode standard en appel. La compatibilité audio dépend du téléphone ; testez avec un interlocuteur consentant.","Android 13+: Shizuku (ADB) or Root/Magisk via Shizuku/Sui. No standard in-call mode. Hardware compatibility varies; test with a consenting recipient."));
        settingRow(group,CallDesign.BACK,t("Retour aux réglages","Back to settings"),"",this::settings);
    }
    void switchRow(LinearLayout parent,String title,String desc,boolean checked,java.util.function.Consumer<Boolean> action){
        LinearLayout row=Ui.row(this);row.setPadding(Ui.dp(this,6),Ui.dp(this,10),Ui.dp(this,4),Ui.dp(this,10));int fg=Ui.foreground(Ui.PANEL);LinearLayout text=Ui.column(this);row.addView(text,new LinearLayout.LayoutParams(0,-2,1));text.addView(Ui.text(this,title,15,fg,true));text.addView(Ui.text(this,desc,12,fg,false));Switch toggle=new Switch(this);toggle.setChecked(checked);toggle.setContentDescription(title);toggle.setThumbTintList(android.content.res.ColorStateList.valueOf(checked?Ui.BLUE:Ui.MUTED));row.addView(toggle);parent.addView(row,new LinearLayout.LayoutParams(-1,-2));toggle.setOnCheckedChangeListener((v,on)->{toggle.setThumbTintList(android.content.res.ColorStateList.valueOf(on?Ui.BLUE:Ui.MUTED));action.accept(on);});
    }
    void appearance(){
        page(4,t("Personnalisation","Customization"));SharedPreferences p=Ui.appearance(this);
        Ui.caption(this,root,t("Modifiez les couleurs, la forme des boutons et la taille du clavier. Les choix sont conservés sur cet appareil.","Change colors, button shape and keypad size. Settings stay on this device."));
        LinearLayout presets=section(t("THÈMES","THEMES"));
        String[] names={"Atomic","AMOLED",t("Clair","Light"),"Ocean","Violet"};int[][] colors={{0xff0c1422,0xff17263a,0xff38bdf8,0xff22c88b},{0xff000000,0xff181818,0xff5eead4,0xff22c88b},{0xfff4f7fc,0xffe1e9f4,0xff075a9c,0xff087c55},{0xff09242b,0xff153c46,0xff67e8f9,0xff2dd4bf},{0xff1a1428,0xff302342,0xffc4a0ff,0xffa7f3d0}};
        LinearLayout themeRow=null;for(int i=0;i<names.length;i++){final int index=i;int[] palette=colors[i];if(i%2==0){themeRow=Ui.row(this);presets.addView(themeRow);}LinearLayout tile=Ui.column(this);tile.setPadding(Ui.dp(this,10),Ui.dp(this,12),Ui.dp(this,10),Ui.dp(this,12));android.graphics.drawable.GradientDrawable surface=Ui.shape(this,palette[0],14);boolean chosen=Ui.BG==palette[0]&&Ui.PANEL==palette[1]&&Ui.BLUE==palette[2]&&Ui.GREEN==palette[3];surface.setStroke(Ui.dp(this,chosen?2:1),palette[2]);tile.setBackground(surface);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(Ui.dp(this,4),Ui.dp(this,4),Ui.dp(this,4),Ui.dp(this,4));themeRow.addView(tile,lp);LinearLayout swatches=Ui.row(this);tile.addView(swatches);for(int j=1;j<4;j++){android.view.View dot=new android.view.View(this);dot.setBackground(Ui.shape(this,palette[j],7));LinearLayout.LayoutParams dp=new LinearLayout.LayoutParams(Ui.dp(this,18),Ui.dp(this,18));dp.setMargins(0,0,Ui.dp(this,5),0);swatches.addView(dot,dp);}Ui.gap(this,tile,6);tile.addView(Ui.text(this,(chosen?"✓ ":"")+names[i],14,Ui.foreground(palette[0]),true));tile.setFocusable(true);tile.setOnClickListener(v->{int[] c=colors[index];p.edit().putInt("bg",c[0]).putInt("panel",c[1]).putInt("accent",c[2]).putInt("call",c[3]).apply();appearance();});}
        LinearLayout custom=section(t("COULEURS PERSONNALISÉES","CUSTOM COLORS"));
        color(custom,"bg",t("Fond","Background"),Ui.BG);color(custom,"panel",t("Cartes et touches","Cards and keys"),Ui.PANEL);color(custom,"accent",t("Accent","Accent"),Ui.BLUE);color(custom,"call",t("Bouton d’appel","Call button"),Ui.GREEN);
        LinearLayout layout=section(t("DISPOSITION","LAYOUT"));
        option(layout,CallDesign.SQUARE,t("Forme des boutons","Button shape"),new String[]{t("Carré","Square"),t("Arrondi","Rounded"),t("Pilule","Pill")},i->{p.edit().putInt("round",new int[]{4,20,40}[i]).apply();appearance();});
        option(layout,CallDesign.HEIGHT,t("Hauteur des touches","Key height"),new String[]{t("Compact","Compact"),t("Normal","Normal"),t("Grand","Large")},i->{p.edit().putInt("keyHeight",new int[]{48,56,70}[i]).apply();appearance();});
        option(layout,CallDesign.TEXT_SIZE,t("Taille du texte","Text size"),new String[]{"90%","100%","115%","130%"},i->{p.edit().putFloat("scale",new float[]{.9f,1f,1.15f,1.3f}[i]).apply();appearance();});
        option(layout,CallDesign.HOME,t("Écran au démarrage","Start screen"),new String[]{t("Clavier","Dial"),t("Récents","Recents"),t("Contacts","Contacts")},i->{p.edit().putInt("start",i).apply();appearance();});
        switchRow(layout,t("Lettres du clavier","Keypad letters"),t("Afficher ABC, DEF…","Show ABC, DEF…"),p.getBoolean("letters",true),v->p.edit().putBoolean("letters",v).apply());
        switchRow(layout,t("Retour haptique","Haptic feedback"),t("Vibration des touches","Key vibration"),p.getBoolean("haptic",false),v->p.edit().putBoolean("haptic",v).apply());
        settingRow(layout,CallDesign.RESET,t("Réinitialiser l’apparence","Reset appearance"),t("Restaurer le thème Atomic","Restore Atomic theme"),()->{p.edit().clear().apply();appearance();});
        Ui.button(this,root,t("Retour aux réglages","Back to settings"),this::settings);
    }
    void option(LinearLayout l,int symbol,String title,String[] values,java.util.function.IntConsumer cb){settingRow(l,symbol,title,"",()->{CallDesign.Choice[] options=new CallDesign.Choice[values.length];for(int i=0;i<values.length;i++)options[i]=new CallDesign.Choice(symbol,values[i],"");CallDesign.choices(this,title,t("Choisissez une option","Choose an option"),options,-1,cb);});}
    void toggle(LinearLayout l,String text,boolean val,java.util.function.Consumer<Boolean> cb){Switch s=new Switch(this);s.setText(text);s.setTextColor(Ui.TEXT);s.setChecked(val);s.setPadding(0,Ui.dp(this,8),0,Ui.dp(this,8));l.addView(s);s.setOnCheckedChangeListener((v,b)->cb.accept(b));}
    void color(LinearLayout l,String key,String title,int value){String hex=String.format(Locale.ROOT,"#%06X",value&0xffffff);settingRow(l,CallDesign.PALETTE,title,hex,()->{EditText e=new EditText(this);e.setSingleLine();e.setText(hex);new AlertDialog.Builder(this).setTitle(title).setView(e).setPositiveButton("OK",(d,w)->{String s=e.getText().toString().trim();try{if(!s.matches("#[0-9a-fA-F]{6}"))throw new IllegalArgumentException();int v=android.graphics.Color.parseColor(s);int bg=key.equals("bg")?v:Ui.BG;int panel=key.equals("panel")?v:Ui.PANEL;if(Ui.foreground(bg)!=Ui.foreground(panel)){Ui.toast(this,t("Choisissez un fond et des cartes de luminosité similaire (ou un thème).","Choose background and cards of similar brightness (or a theme)."));return;}Ui.appearance(this).edit().putInt(key,v).apply();appearance();}catch(IllegalArgumentException ex){Ui.toast(this,t("Couleur invalide, format #RRGGBB","Invalid color, format #RRGGBB"));}}).setNegativeButton(t("Annuler","Cancel"),null).show();});}
    android.app.Dialog soundPreview;
    boolean importingSound=false;
    void previewSounds(){if(getSystemService(android.media.AudioManager.class).getMode()!=android.media.AudioManager.MODE_NORMAL){Ui.toast(this,t("Préécoute disponible uniquement hors appel","Preview available only outside calls"));return;}if(soundPreview!=null)soundPreview.dismiss();stopPlayback();soundPreview=Advanced.showSounds(this,false);}
    void manageSounds(){
        page(4,t("Mes sons","My sounds"));
        Ui.caption(this,root,t("Importez des sons depuis votre appareil. Ils restent privés et sont disponibles pendant les appels. 20 Mo maximum par fichier, 40 fichiers au total.","Import sounds from your device. They stay private and are available during calls. Max 20 MB per file, 40 files total."));
        LinearLayout c=section(t("BIBLIOTHÈQUE","LIBRARY"));
        settingRow(c,CallDesign.PLUS,t("Ajouter un son","Add sound"),t("MP3, WAV, M4A, OGG…","MP3, WAV, M4A, OGG…"),()->{
            if(importingSound)return;
            try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*"),91);}
            catch(ActivityNotFoundException e){Ui.toast(this,t("Sélecteur de fichiers indisponible","File picker unavailable"));}
        });
        settingRow(c,CallDesign.MUSIC,t("Préécouter hors appel","Preview outside calls"),t("Vérifier le fichier, sans transmission","Check the file, no transmission"),this::previewSounds);
        java.io.File[] files=Advanced.sounds(this);
        if(files.length==0)Ui.caption(this,c,t("Aucun son personnalisé","No custom sounds"));
        for(java.io.File f:files){
            settingRow(c,CallDesign.TRASH,Advanced.name(f),t("Supprimer ce son","Delete this sound"),()->new AlertDialog.Builder(this).setTitle(Advanced.name(f)).setMessage(t("Supprimer la copie locale de ce son ?","Delete the local copy of this sound?")).setPositiveButton(t("Supprimer","Delete"),(d,w)->{
                if(soundPreview!=null)soundPreview.dismiss();
                if(!f.delete())Ui.toast(this,t("Suppression impossible","Deletion failed"));
                manageSounds();
            }).setNegativeButton(t("Annuler","Cancel"),null).show());
        }
        Ui.button(this,root,t("Retour aux fonctions avancées","Back to advanced features"),this::advancedSettings);
    }
    void importSound(Uri uri){
        if(importingSound)return;
        importingSound=true;
        final Context context=getApplicationContext();
        Ui.toast(this,t("Importation du son…","Importing sound…"));
        new Thread(()->{
            String error=null;
            try{Advanced.importAudio(context,uri);}catch(Exception e){android.util.Log.w("AtomicSoundboard","Import failed",e);error=e.getMessage();}
            final String result=error;
            runOnUiThread(()->{
                importingSound=false;
                if(isDestroyed()||isFinishing())return;
                Ui.toast(this,result==null?t("Son ajouté","Sound added"):result);
                if(tab==4&&!setupMode)manageSounds();
            });
        },"atomic-sound-import").start();
    }
    android.media.MediaPlayer player;
    void stopPlayback(){if(player!=null){try{player.release();}catch(RuntimeException ignored){}player=null;}}
    @Override protected void onStop(){updates.pause();if(soundPreview!=null){soundPreview.dismiss();soundPreview=null;}stopPlayback();super.onStop();}
    void recordings(){
        page(4,"ATOMIC Recorder");stopPlayback();
        Ui.caption(this,root,t("Enregistrements privés • export uniquement à votre demande.","Private recordings • export only on request."));
        java.io.File[] files=Recorder.directory(this).listFiles((dir,n)->RecordingNames.isAudio(n));
        if(files==null||files.length==0)Ui.label(this,root,t("Aucun enregistrement","No recordings"),16);
        else{
            long totalBytes=0;for(java.io.File file:files)totalBytes+=file.length();
            Ui.caption(this,root,files.length+" "+t("enregistrement(s)","recording(s)")+" • "+android.text.format.Formatter.formatFileSize(this,totalBytes));
            Arrays.sort(files,Comparator.comparingLong(java.io.File::lastModified).reversed());
            for(java.io.File file:files){
                LinearLayout item=Ui.card(this,root);
                String name=file.getName(),stem=RecordingNames.stem(name);
                String date=java.text.DateFormat.getDateTimeInstance().format(new Date(file.lastModified()));
                boolean generated=stem.matches("[0-9]{13}-[0-9a-fA-F-]{36}(-remote|-both)?");
                String title=generated?t("Enregistrement","Recording")+" • "+date:stem;
                Ui.label(this,item,title,16);
                String mode=generated&&stem.endsWith("-remote")?t("Interlocuteur uniquement (demandé)","Remote only (requested)"):generated&&stem.endsWith("-both")?t("Les deux voix","Both voices"):"";
                Ui.caption(this,item,(generated?"":date+" • ")+RecordingNames.extension(name).substring(1).toUpperCase(Locale.ROOT)+" • "+android.text.format.Formatter.formatFileSize(this,file.length())+(mode.isEmpty()?"":" • "+mode));
                LinearLayout actions=Ui.row(this);item.addView(actions);
                Ui.weight(Ui.button(this,actions,t("Lire","Play"),()->playRecording(file)));
                Ui.weight(Ui.button(this,actions,t("Télécharger","Download"),()->chooseRecordingExport(file)));
                LinearLayout extra=Ui.row(this);item.addView(extra);
                Ui.weight(Ui.button(this,extra,t("Renommer","Rename"),()->renameRecording(file)));
                Ui.weight(Ui.button(this,extra,t("Supprimer","Delete"),()->new AlertDialog.Builder(this).setMessage(t("Supprimer cet enregistrement ?","Delete this recording?")).setPositiveButton("OK",(d,w)->{if(recordingExportBusy)return;stopPlayback();if(!file.delete())Ui.toast(this,t("Suppression impossible","Deletion failed"));recordings();}).setNegativeButton(t("Annuler","Cancel"),null).show()));
            }
        }
        Ui.button(this,root,t("Arrêter la lecture","Stop playback"),this::stopPlayback);
        Ui.button(this,root,t("Retour","Back"),this::settings);
    }
    void playRecording(java.io.File file){
        stopPlayback();
        final android.media.MediaPlayer mp=new android.media.MediaPlayer();player=mp;
        LinearLayout content=Ui.column(this);int pad=Ui.dp(this,20);content.setPadding(pad,pad,pad,pad);
        TextView position=new TextView(this);content.addView(position);
        SeekBar seek=new SeekBar(this);seek.setContentDescription(t("Position de lecture","Playback position"));content.addView(seek);seek.setEnabled(false);
        Button play=new Button(this);play.setText(t("Chargement…","Loading…"));play.setEnabled(false);content.addView(play);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(RecordingNames.stem(file.getName())).setView(content).setNegativeButton(t("Fermer","Close"),null).create();
        android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
        final boolean[] dragging={false},prepared={false};
        Runnable tick=new Runnable(){public void run(){
            if(!dialog.isShowing()||player!=mp)return;
            if(prepared[0])try{
                int pos=mp.getCurrentPosition(),dur=mp.getDuration();
                if(!dragging[0])seek.setProgress(pos);
                position.setText(playTime(pos)+" / "+playTime(dur));
            }catch(RuntimeException ignored){}
            handler.postDelayed(this,250);
        }};
        dialog.setOnDismissListener(d->{handler.removeCallbacksAndMessages(null);if(player==mp)stopPlayback();});
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){dragging[0]=true;}
            public void onProgressChanged(SeekBar s,int progress,boolean user){if(user&&prepared[0]&&player==mp)position.setText(playTime(progress)+" / "+playTime(s.getMax()));}
            public void onStopTrackingTouch(SeekBar s){dragging[0]=false;if(prepared[0]&&player==mp)try{mp.seekTo(s.getProgress());}catch(RuntimeException ignored){}}
        });
        play.setOnClickListener(v->{if(player!=mp||!prepared[0])return;try{if(mp.isPlaying()){mp.pause();play.setText(t("Reprendre","Resume"));}else{mp.start();play.setText(t("Pause","Pause"));}}catch(RuntimeException e){dialog.dismiss();}});
        mp.setOnPreparedListener(p->{if(player!=mp||!dialog.isShowing())return;try{prepared[0]=true;seek.setMax(Math.max(0,p.getDuration()));seek.setEnabled(true);play.setEnabled(true);p.start();play.setText(t("Pause","Pause"));}catch(RuntimeException e){dialog.dismiss();}});
        mp.setOnCompletionListener(p->{if(player==mp){play.setText(t("Relire","Replay"));}});
        mp.setOnErrorListener((p,what,extra)->{if(player==mp){dialog.dismiss();Ui.toast(this,t("Lecture impossible","Playback failed"));}return true;});
        dialog.show();
        try{mp.setDataSource(file.getAbsolutePath());mp.prepareAsync();handler.post(tick);}catch(Exception e){dialog.dismiss();Ui.toast(this,t("Lecture impossible","Playback failed"));}
    }
    String playTime(int millis){long s=Math.max(0,millis)/1000;return String.format(Locale.ROOT,"%d:%02d",s/60,s%60);}
    void renameRecording(java.io.File file){
        if(recordingExportBusy||pendingRecordingExport!=null)return;
        EditText input=new EditText(this);input.setSingleLine(true);input.setText(RecordingNames.stem(file.getName()));input.selectAll();
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(t("Renommer l’enregistrement","Rename recording")).setView(input).setPositiveButton(t("Enregistrer","Save"),null).setNegativeButton(t("Annuler","Cancel"),null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try{
                String next=RecordingNames.renamed(file.getName(),input.getText().toString());
                if(!next.equals(file.getName())){
                    java.io.File target=new java.io.File(Recorder.directory(this),next);
                    if(target.exists()){input.setError(t("Ce nom existe déjà","This name already exists"));return;}
                    stopPlayback();java.nio.file.Files.move(file.toPath(),target.toPath());
                }
                dialog.dismiss();recordings();
            }catch(IllegalArgumentException e){input.setError(t("Nom invalide (1 à 120 caractères, sans séparateur)","Invalid name (1–120 characters, no separators)"));}
            catch(Exception e){input.setError(t("Renommage impossible","Rename failed"));}
        }));dialog.show();
    }
    void chooseRecordingExport(java.io.File file){
        if(recordingExportBusy||pendingRecordingExport!=null)return;
        if(!file.isFile())return;
        pendingRecordingExport=file.getName();
        String mime=file.getName().endsWith(".wav")?"audio/wav":"audio/mp4";
        try{startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(mime).putExtra(Intent.EXTRA_TITLE,file.getName()),92);}
        catch(RuntimeException e){pendingRecordingExport=null;Ui.toast(this,t("Sélecteur de fichiers indisponible","File picker unavailable"));}
    }
    void exportRecording(String name,Uri destination){
        if(recordingExportBusy||!RecordingNames.isAudio(name))return;
        java.io.File file=new java.io.File(Recorder.directory(this),name);
        if(!file.isFile())return;
        recordingExportBusy=true;
        Ui.toast(this,t("Export en cours…","Exporting…"));
        new Thread(()->{
            boolean ok=false;
            try(java.io.InputStream in=new java.io.FileInputStream(file);java.io.OutputStream out=getContentResolver().openOutputStream(destination,"w")){
                if(out==null)throw new java.io.IOException("No destination");
                byte[] buffer=new byte[32768];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);out.flush();
            }catch(Exception e){android.util.Log.w("AtomicRecorder","Export failed",e);runOnUiThread(()->{recordingExportBusy=false;if(!isDestroyed())Ui.toast(this,t("Export incomplet • original conservé","Export incomplete • original kept"));});return;}
            runOnUiThread(()->{recordingExportBusy=false;if(!isDestroyed())Ui.toast(this,t("Enregistrement téléchargé","Recording exported"));});
        },"recording-export").start();
    }
    @Override protected void onResume(){super.onResume();updates.resume();
        if(!setupMode&&(AtomicInCallService.instance==null||AtomicInCallService.instance.current()==null)&&(readinessPage||(role(RoleManager.ROLE_DIALER)&&!missingCallChecks().isEmpty()))){callReadiness();return;}if(tab==0&&!setupMode)refreshLineButton();if(tab==1&&!setupMode&&recentsView!=null)recentsView.refresh();if(tab==2&&!setupMode&&contactsView!=null)contactsView.refresh();
        if(!setupMode&&role(RoleManager.ROLE_DIALER)&&Build.VERSION.SDK_INT>=33&&!allowed(Manifest.permission.POST_NOTIFICATIONS)&&!getSharedPreferences("setup",MODE_PRIVATE).getBoolean("notificationUpgradeAsked",false)){
            getSharedPreferences("setup",MODE_PRIVATE).edit().putBoolean("notificationUpgradeAsked",true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},81);
        }
    }
    void notificationSettings(){
        if(Build.VERSION.SDK_INT>=33&&!allowed(Manifest.permission.POST_NOTIFICATIONS)&&shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)){requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},81);return;}
        try{startActivityForResult(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()),24);}catch(RuntimeException e){appInfo();}
    }
    String notificationStatus(){
        if(!AtomicInCallService.canNotify(this))return t("Désactivées — risque de manquer un appel","Disabled — calls may be missed");
        NotificationChannel incoming=getSystemService(NotificationManager.class).getNotificationChannel(AtomicInCallService.CHANNEL);
        if(incoming==null||incoming.getImportance()<NotificationManager.IMPORTANCE_HIGH)return t("Appels entrants : priorité insuffisante","Incoming calls: priority too low");
        if(Build.VERSION.SDK_INT>=34&&!getSystemService(NotificationManager.class).canUseFullScreenIntent())return t("Écran plein écran non autorisé","Full-screen alerts not allowed");
        NotificationManager manager=getSystemService(NotificationManager.class);
        NotificationChannel missed=manager.getNotificationChannel(AtomicInCallService.MISSED),ongoing=manager.getNotificationChannel(AtomicInCallService.ONGOING);
        if(missed==null||missed.getImportance()==NotificationManager.IMPORTANCE_NONE)return t("Appels manqués : notifications désactivées","Missed-call notifications disabled");
        if(ongoing==null||ongoing.getImportance()==NotificationManager.IMPORTANCE_NONE)return t("Appels en cours : notifications désactivées","Ongoing-call notifications disabled");
        return t("Autorisées • appels entrants prioritaires","Allowed • high-priority incoming calls");
    }
    List<PhoneAccountHandle> availableLines(){
        if(checkSelfPermission(Manifest.permission.READ_PHONE_STATE)!=PackageManager.PERMISSION_GRANTED)return Collections.emptyList();
        try{return new ArrayList<>(telecom().getCallCapablePhoneAccounts());}catch(SecurityException ex){return Collections.emptyList();}catch(RuntimeException ex){return Collections.emptyList();}
    }
    PhoneAccountHandle effectiveLine(List<PhoneAccountHandle> live){
        if(explicitLine)return live.contains(selectedLine)?selectedLine:null;
        if(live.size()==1)return live.get(0);
        if(checkSelfPermission(Manifest.permission.READ_PHONE_STATE)!=PackageManager.PERMISSION_GRANTED)return null;
        try{PhoneAccountHandle preferred=telecom().getDefaultOutgoingPhoneAccount("tel");return live.contains(preferred)?preferred:null;}catch(SecurityException ex){return null;}catch(RuntimeException ex){return null;}
    }
    String lineLabel(PhoneAccountHandle handle,List<PhoneAccountHandle> live){
        if(handle==null)return t("Choisir la ligne","Choose line");
        if(checkSelfPermission(Manifest.permission.READ_PHONE_STATE)==PackageManager.PERMISSION_GRANTED){try{PhoneAccount a=telecom().getPhoneAccount(handle);if(a!=null&&a.getLabel()!=null)return a.getLabel().toString();}catch(SecurityException ignored){}catch(RuntimeException ignored){}}
        return "SIM / eSIM "+(live.indexOf(handle)+1);
    }
    void refreshLineButton(){
        if(lineButton==null||tab!=0||setupMode)return;
        List<PhoneAccountHandle> live=availableLines();PhoneAccountHandle effective=effectiveLine(live);
        String label=explicitLine?(effective!=null?t("Ligne : ","Line: ")+lineLabel(effective,live):t("Ligne indisponible • changer","Line unavailable • change")):effective!=null?t("Automatique : ","Automatic: ")+lineLabel(effective,live):t("Automatique • choix Android","Automatic • Android selection");
        lineButton.setText(label+"  ▾");
        lineButton.setContentDescription(label+". "+t("Appuyer pour changer de ligne","Tap to change line"));
    }
    void cycleLine(){showLinePicker(null);}
    void showLinePicker(String pendingNumber){
        List<PhoneAccountHandle> live=availableLines();
        List<CallDesign.Choice> rows=new ArrayList<>();
        rows.add(new CallDesign.Choice(CallDesign.DEFAULT_LINE,t("Automatique (Android)","Automatic (Android)"),t("Utiliser la préférence système ou demander la SIM","Use system preference or ask for SIM")));
        for(PhoneAccountHandle h:live)rows.add(new CallDesign.Choice(CallDesign.SIM,lineLabel(h,live),t("Utiliser cette ligne","Use this line")));
        int selected=explicitLine?(live.contains(selectedLine)?live.indexOf(selectedLine)+1:-1):0;
        CallDesign.choices(this,t("Sélectionner la carte SIM","Select SIM card"),t("SIM ou eSIM pour les appels sortants","SIM or eSIM for outgoing calls"),rows.toArray(new CallDesign.Choice[0]),selected,index->{
            if(index==0){explicitLine=false;selectedLine=null;}
            else{PhoneAccountHandle chosen=live.get(index-1);if(!availableLines().contains(chosen)){refreshLineButton();Ui.toast(this,t("Cette ligne n’est plus disponible","This line is no longer available"));return;}explicitLine=true;selectedLine=chosen;}
            refreshLineButton();if(pendingNumber!=null)dialSelected(pendingNumber);
        });
    }
    boolean isEmergency(String n){
        if(android.telephony.PhoneNumberUtils.isEmergencyNumber(n))return true;
        try{return getSystemService(android.telephony.TelephonyManager.class).isEmergencyNumber(n);}catch(SecurityException ex){return false;}catch(RuntimeException ex){return false;}
    }
    void chooseLine(){
        String n=number.getText().toString().trim();if(n.isEmpty())return;
        if(isEmergency(n)){
            if(checkSelfPermission(Manifest.permission.CALL_PHONE)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.CALL_PHONE},13);return;}
            try{telecom().placeCall(Uri.fromParts("tel",n,null),new Bundle());}catch(SecurityException ex){Ui.toast(this,t("Utilisez le téléphone système pour l’urgence","Use the system phone for emergency calls"));}catch(RuntimeException ex){Ui.toast(this,t("Utilisez le téléphone système pour l’urgence","Use the system phone for emergency calls"));}
            return;
        }
        if(checkSelfPermission(Manifest.permission.CALL_PHONE)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.CALL_PHONE},13);return;}
        dialSelected(n);
    }
    void dialSelected(String n){
        if(explicitLine){PhoneAccountHandle handle=effectiveLine(availableLines());if(handle==null){refreshLineButton();showLinePicker(n);return;}place(n,handle);}
        else place(n,effectiveLine(availableLines()));
    }
    void place(String n,PhoneAccountHandle h){
        // Permissions may change while the SIM selection dialog is visible.
        if(checkSelfPermission(Manifest.permission.CALL_PHONE)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.CALL_PHONE},13);
            return;
        }
        try{
            Bundle b=new Bundle();
            if(h!=null){if(!availableLines().contains(h)){refreshLineButton();showLinePicker(n);return;}b.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE,h);}
            // Null account deliberately delegates selection to Telecom. Never silently replace an explicit SIM.
            telecom().placeCall(Uri.fromParts("tel",n,null),b);
        }catch(SecurityException e){
            Ui.toast(this,t("Autorisation d'appel refusée.","Call permission denied."));
        }catch(RuntimeException e){
            Ui.toast(this,t("Appel impossible","Could not place call"));
        }
    }
    void showRecentCalls(){
        page(1,t("Récents","Recents"));
        if(!role(RoleManager.ROLE_DIALER)){Ui.caption(this,root,t("L’historique nécessite le rôle Téléphone par défaut.","Recents require the default phone role."));Ui.button(this,root,t("Configurer","Set up"),this::beginSetup);return;}
        if(!allowed(Manifest.permission.READ_CALL_LOG)){Ui.caption(this,root,t("Autorisez l’accès au journal d’appels.","Allow access to call history."));Ui.button(this,root,t("Autoriser","Allow"),()->requestPermissions(new String[]{Manifest.permission.READ_CALL_LOG},14));return;}
        recentsView=new RecentCallsView(this,root);
        recentsView.refresh();
    }
    void recallRecent(String raw){
        if(ShieldRules.normalize(raw).isEmpty())return;
        draft=raw;home();chooseLine();
    }
    void showRecords(boolean history){
        if(history){showRecentCalls();return;}
        page(2,t("Contacts","Contacts"));
        if(!allowed(Manifest.permission.READ_CONTACTS)){Ui.caption(this,root,t("Autorisez l’accès aux contacts.","Allow contact access."));Ui.button(this,root,t("Autoriser","Allow"),()->requestPermissions(new String[]{Manifest.permission.READ_CONTACTS},14));return;}
        contactsView=new ContactsView(this,root);
        contactsView.refresh();
    }
    void shield(){
        page(3,"ATOMIC Shield");SharedPreferences p=getSharedPreferences("shield",MODE_PRIVATE);
        boolean granted=role(RoleManager.ROLE_CALL_SCREENING),enabled=p.getBoolean("enabled",false),active=granted&&enabled;
        LinearLayout state=section(t("ÉTAT DE LA PROTECTION","PROTECTION STATUS"));
        LinearLayout top=Ui.row(this);state.addView(top);int fg=Ui.foreground(Ui.PANEL);
        top.addView(CallDesign.icon(this,CallDesign.SHIELD,active?Ui.GREEN:fg),new LinearLayout.LayoutParams(Ui.dp(this,44),Ui.dp(this,44)));
        LinearLayout details=Ui.column(this);details.setPadding(Ui.dp(this,12),0,0,0);top.addView(details,new LinearLayout.LayoutParams(0,-2,1));
        details.addView(Ui.text(this,active?t("Protection active","Protection active"):t("Protection inactive","Protection inactive"),20,fg,true));
        details.addView(Ui.text(this,t("Filtrage local • sans serveur","Local screening • no server"),12,fg,false));
        Ui.gap(this,state,10);LinearLayout stats=Ui.row(this);state.addView(stats);
        shieldStat(stats,p.getInt("count",0),t("Bloqués","Blocked"));shieldStat(stats,p.getInt("silenced_count",0),t("Silencieux","Silenced"));
        switchRow(state,t("Activer la protection","Enable protection"),granted?t("Appliquer les règles choisies","Apply selected rules"):t("Rôle Android nécessaire","Android role required"),enabled,on->{p.edit().putBoolean("enabled",on).apply();if(on&&!granted)requestRole(RoleManager.ROLE_CALL_SCREENING);shield();});
        if(!granted)settingRow(state,CallDesign.SHIELD,t("Autoriser le filtrage Android","Authorize Android screening"),t("Configuration requise","Setup required"),()->requestRole(RoleManager.ROLE_CALL_SCREENING));
        LinearLayout identification=section(t("IDENTIFICATION DES APPELS","CALLER IDENTIFICATION"));
        Ui.caption(this,identification,t("Les avertissements apparaissent même si le filtrage est inactif. Les préfixes ne prouvent pas une arnaque ; les signalements restent personnels.","Warnings appear even when screening is disabled. Prefixes do not prove fraud; reports are personal."));
        settingRow(identification,CallDesign.INFO,t("Mes signalements","My reports"),CallerBadge.reports(this).getAll().size()+" "+t("numéros","numbers"),this::reportSettings);
        LinearLayout protection=section(t("RÈGLES AUTOMATIQUES","AUTOMATIC RULES"));
        switchRow(protection,t("Préfixes automatisés français","French automated prefixes"),t("Plages ARCEP • appels légitimes possibles","ARCEP ranges • legitimate calls possible"),p.getBoolean("prefixes",false),on->{p.edit().putBoolean("prefixes",on).apply();});
        boolean silence=p.getBoolean("auto_silence",true);
        settingRow(protection,CallDesign.SLIDERS,t("Action sur les préfixes suspects","Action for suspect prefixes"),silence?t("Mettre en silencieux","Silence"):t("Refuser l’appel","Reject call"),()->new AlertDialog.Builder(this).setTitle(t("Action automatique","Automatic action")).setSingleChoiceItems(new String[]{t("Silencieux (recommandé)","Silence (recommended)"),t("Refuser","Reject")},silence?0:1,(d,w)->{p.edit().putBoolean("auto_silence",w==0).apply();d.dismiss();shield();}).setNegativeButton(t("Annuler","Cancel"),null).show());
        switchRow(protection,t("Numéros absents des contacts","Numbers outside contacts"),t("Silencieux uniquement • attention aux appels attendus","Silence only • expected callers may be affected"),p.getBoolean("unknown_silence",false),on->{if(on&&!allowed(Manifest.permission.READ_CONTACTS)){requestPermissions(new String[]{Manifest.permission.READ_CONTACTS},14);shield();return;}p.edit().putBoolean("unknown_silence",on).apply();});
        settingRow(protection,CallDesign.PLUS,t("Préfixes personnalisés","Custom prefixes"),p.getStringSet("custom_prefixes",Collections.emptySet()).size()+" "+t("règles","rules"),()->prefixSettings(p));
        settingRow(protection,CallDesign.SHIELD,t("Plages de numéros bloquées","Blocked number ranges"),RangeSettings.ranges(this).size()+" "+t("plage(s)","range(s)"),this::rangeSettings);
        LinearLayout safe=section(t("EXCEPTIONS ET SÉCURITÉ","EXCEPTIONS AND SAFETY"));
        Ui.caption(this,safe,t("Liste blanche, services publics répertoriés et numéros courts protégés. Les contacts connus sont exemptés des règles automatiques ; la liste noire explicite reste prioritaire hors exceptions protégées.","Allow list, listed public services and short numbers are protected. Known contacts bypass automatic rules; explicit block list takes priority except protected exceptions."));
        if(!allowed(Manifest.permission.READ_CONTACTS))settingRow(safe,CallDesign.PERSON,t("Autoriser les contacts","Allow contacts"),t("Nécessaire pour les règles automatiques sûres","Required for safe automatic rules"),()->requestPermissions(new String[]{Manifest.permission.READ_CONTACTS},14));
        ruleSection(p,"blocked","trusted",t("LISTE NOIRE","BLOCK LIST"),t("Numéros refusés explicitement","Explicitly rejected numbers"));
        ruleSection(p,"trusted","blocked",t("LISTE BLANCHE","ALLOW LIST"),t("Exceptions prioritaires","Priority exceptions"));
        LinearLayout audit=section(t("DERNIÈRE ACTIVITÉ","LAST ACTIVITY"));
        String reason=p.getString("last_reason","");
        Ui.caption(this,audit,reason.isEmpty()?t("Aucune intervention enregistrée","No intervention recorded"):shieldReason(reason)+" • "+java.text.DateFormat.getDateTimeInstance().format(new Date(p.getLong("last_time",0))));
        settingRow(audit,CallDesign.INFO,t("Voir les appels bloqués / refusés","View blocked / rejected calls"),"",()->{historyFilter=4;showRecords(true);});
        Ui.caption(this,root,t("Android ne transmet pas les appels masqués à ce service. Aucun numéro ni contact envoyé vers un serveur.","Android does not deliver withheld calls to this service. No numbers or contacts sent to a server."));
    }
    void rangeSettings(){
        page(3,t("Plages bloquées","Blocked ranges"));SharedPreferences p=RangeSettings.prefs(this);
        Ui.caption(this,root,t("Les plages refusent les appels entre deux numéros, bornes incluses. Shield doit être actif. Les contacts et exceptions sont protégés ; sans accès fiable aux contacts, la règle laisse passer l’appel.","Ranges reject calls between two numbers, inclusive. Shield must be active. Contacts and exceptions are protected; if contact lookup is unavailable, the rule allows the call."));
        LinearLayout config=section(t("DÉTECTION","DETECTION"));
        switchRow(config,t("Proposer les plages suspectes","Suggest suspect ranges"),t("Deux signalements ou blocages proches • confirmation obligatoire","Two nearby reports or blocks • confirmation required"),p.getBoolean("suggest_ranges",true),on->p.edit().putBoolean("suggest_ranges",on).apply());
        Ui.button(this,root,t("Ajouter une plage manuellement","Add a range manually"),()->RangeSettings.edit(this,this::rangeSettings));
        LinearLayout list=section(t("INTERVALLES ENREGISTRÉS","SAVED RANGES"));
        Set<String> saved=new TreeSet<>(RangeSettings.ranges(this));
        if(saved.isEmpty())Ui.caption(this,list,t("Aucune plage bloquée","No blocked ranges"));
        for(String key:saved){
            ShieldRanges r=ShieldRanges.parse(key);if(r==null)continue;
            settingRow(list,CallDesign.TRASH,RangeSettings.format(r.first)+" → "+RangeSettings.format(r.last),r.size()+" "+t("numéros • retirer","numbers • remove"),()->new AlertDialog.Builder(this).setMessage(t("Retirer cette plage ?","Remove this range?")).setPositiveButton("OK",(d,w)->{Set<String> current=new HashSet<>(RangeSettings.ranges(this));current.remove(key);p.edit().putStringSet("blocked_ranges",current).apply();rangeSettings();}).setNegativeButton(t("Annuler","Cancel"),null).show());
        }
        Ui.button(this,root,t("Retour à Shield","Back to Shield"),this::shield);
    }
    void reportSettings(){
        page(3,t("Mes signalements","My reports"));
        Ui.caption(this,root,t("Signalements personnels, sans partage et sans blocage automatique.","Personal reports, no sharing or automatic blocking."));
        Ui.button(this,root,t("Signaler un numéro","Report a number"),()->{
            EditText input=new EditText(this);input.setSingleLine();input.setInputType(android.text.InputType.TYPE_CLASS_PHONE);
            new AlertDialog.Builder(this).setTitle(t("Numéro de téléphone","Phone number")).setView(input).setPositiveButton(t("Continuer","Continue"),(d,w)->CallerBadge.report(this,input.getText().toString(),this::reportSettings)).setNegativeButton(t("Annuler","Cancel"),null).show();
        });
        LinearLayout group=section(t("NUMÉROS SIGNALÉS","REPORTED NUMBERS"));
        Map<String,?> all=CallerBadge.reports(this).getAll();
        if(all.isEmpty())Ui.caption(this,group,t("Aucun signalement","No reports"));
        for(String n:new TreeSet<>(all.keySet())){
            String value=String.valueOf(all.get(n));
            String label="scam".equals(value)?t("Arnaque suspectée","Suspected scam"):"marketing".equals(value)?t("Démarchage","Telemarketing"):t("Spam","Spam");
            settingRow(group,CallDesign.SHIELD,n,label,()->CallerBadge.report(this,n,this::reportSettings));
        }
        Ui.button(this,root,t("Retour à Shield","Back to Shield"),this::shield);
    }
    void shieldStat(LinearLayout row,int count,String label){
        LinearLayout box=Ui.column(this);box.setGravity(android.view.Gravity.CENTER);box.setPadding(0,Ui.dp(this,6),0,Ui.dp(this,6));row.addView(box,new LinearLayout.LayoutParams(0,-2,1));
        TextView value=Ui.text(this,String.valueOf(count),25,Ui.foreground(Ui.PANEL),true);Ui.center(value);box.addView(value);TextView text=Ui.text(this,label,12,Ui.foreground(Ui.PANEL),false);Ui.center(text);box.addView(text);
    }
    String shieldReason(String reason){switch(reason){case "blacklist":return t("Liste noire","Block list");case "prefix":return t("Préfixe suspect","Suspect prefix");case "range":return t("Plage bloquée","Blocked range");case "unknown":return t("Numéro hors contacts","Outside contacts");default:return reason;}}
    void prefixSettings(SharedPreferences p){
        page(3,t("Préfixes personnalisés","Custom prefixes"));Ui.caption(this,root,t("Les préfixes s’appliquent aux numéros normalisés. Exemple : 012345. Les règles larges peuvent affecter des appels légitimes.","Prefixes match normalized numbers. Example: 012345. Broad rules may affect legitimate calls."));
        Ui.button(this,root,t("Ajouter un préfixe","Add prefix"),()->{
            EditText input=new EditText(this);input.setSingleLine();input.setInputType(android.text.InputType.TYPE_CLASS_PHONE);
            new AlertDialog.Builder(this).setTitle(t("Nouveau préfixe","New prefix")).setView(input).setPositiveButton(t("Ajouter","Add"),(d,w)->{
                String prefix=ShieldRules.normalize(input.getText().toString());
                if(!ShieldRules.validPrefix(prefix)){Ui.toast(this,t("Préfixe invalide : 4 à 10 chiffres","Invalid prefix: 4 to 10 digits"));return;}
                Set<String> set=new TreeSet<>(p.getStringSet("custom_prefixes",Collections.emptySet()));if(set.size()>=100){Ui.toast(this,t("Limite de 100 règles","100-rule limit"));return;}
                set.add(prefix);p.edit().putStringSet("custom_prefixes",set).apply();prefixSettings(p);
            }).setNegativeButton(t("Annuler","Cancel"),null).show();
        });
        LinearLayout group=section(t("RÈGLES","RULES"));
        for(String prefix:new TreeSet<>(p.getStringSet("custom_prefixes",Collections.emptySet())))settingRow(group,CallDesign.TRASH,prefix,t("Supprimer cette règle","Delete this rule"),()->new AlertDialog.Builder(this).setMessage(t("Supprimer ce préfixe ?","Remove this prefix?")).setPositiveButton("OK",(d,w)->{Set<String> set=new HashSet<>(p.getStringSet("custom_prefixes",Collections.emptySet()));set.remove(prefix);p.edit().putStringSet("custom_prefixes",set).apply();prefixSettings(p);}).setNegativeButton(t("Annuler","Cancel"),null).show());
        Ui.button(this,root,t("Retour à Shield","Back to Shield"),this::shield);
    }
    void ruleSection(SharedPreferences p,String key,String other,String title,String subtitle){
        LinearLayout group=section(title);group.addView(Ui.text(this,subtitle,12,Ui.foreground(Ui.PANEL),false));
        settingRow(group,CallDesign.SIM,t("Ajouter un numéro","Add number"),"",()->{
            EditText entry=new EditText(this);entry.setSingleLine();entry.setInputType(android.text.InputType.TYPE_CLASS_PHONE);entry.setHint(t("Numéro de téléphone","Phone number"));
            new AlertDialog.Builder(this).setTitle(title).setView(entry).setPositiveButton(t("Ajouter","Add"),(d,w)->{if(setNumberRule(entry.getText().toString(),key,other)){shield();if("blocked".equals(key))RangeSettings.suggest(this,entry.getText().toString(),this::shield);}}).setNegativeButton(t("Annuler","Cancel"),null).show();
        });
        Set<String> entries=new TreeSet<>(p.getStringSet(key,Collections.emptySet()));if(entries.isEmpty())group.addView(Ui.text(this,t("Aucun numéro","No numbers"),13,Ui.foreground(Ui.PANEL),false));
        for(String n:entries)settingRow(group,CallDesign.EAR,n,t("Appuyer pour retirer","Tap to remove"),()->new AlertDialog.Builder(this).setMessage(t("Retirer ce numéro ?","Remove this number?")).setPositiveButton("OK",(d,w)->{Set<String> set=new HashSet<>(p.getStringSet(key,Collections.emptySet()));set.remove(n);p.edit().putStringSet(key,set).apply();shield();}).setNegativeButton(t("Annuler","Cancel"),null).show());
    }
    boolean setNumberRule(String raw,String target,String other){
        String n=ShieldRules.normalize(raw);if(n.length()<7){Ui.toast(this,t("Numéro invalide","Invalid number"));return false;}
        if("blocked".equals(target)&&PublicNumbers.lookup(raw)!=null){Ui.toast(this,t("Numéro public protégé","Protected public number"));return false;}
        SharedPreferences p=getSharedPreferences("shield",MODE_PRIVATE);Set<String> a=new HashSet<>(p.getStringSet(target,Collections.emptySet())),b=new HashSet<>(p.getStringSet(other,Collections.emptySet()));a.add(n);b.remove(n);p.edit().putStringSet(target,a).putStringSet(other,b).apply();return true;
    }
    void numberActions(String raw,boolean history){
        String n=ShieldRules.normalize(raw);SharedPreferences p=getSharedPreferences("favorites",MODE_PRIVATE);boolean favorite=p.getStringSet("numbers",Collections.emptySet()).contains(n);
        String[] options={favorite?t("Retirer des favoris","Remove favorite"):t("Ajouter aux favoris","Add favorite"),t("Bloquer ce numéro","Block number"),t("Marquer comme fiable","Trust number"),t("Copier le numéro","Copy number"),t("Créer un rappel d’appel","Create call reminder"),t("Signaler / catégoriser le numéro","Report / categorize number"),t("Note privée","Private note")};
        new AlertDialog.Builder(this).setTitle(raw).setItems(options,(d,i)->{if(i==0){if(n.length()<7)return;Set<String> set=new HashSet<>(p.getStringSet("numbers",Collections.emptySet()));if(favorite)set.remove(n);else set.add(n);p.edit().putStringSet("numbers",set).apply();showRecords(history);}else if(i==1){new AlertDialog.Builder(this).setMessage(t("Bloquer les futurs appels de ce numéro ?","Block future calls from this number?")).setPositiveButton("OK",(x,y)->{if(setNumberRule(raw,"blocked","trusted")){Ui.toast(this,t("Numéro bloqué dans Shield","Number added to Shield"));RangeSettings.suggest(this,raw,()->showRecords(history));}}).setNegativeButton(t("Annuler","Cancel"),null).show();}else if(i==2){if(setNumberRule(raw,"trusted","blocked"))Ui.toast(this,t("Numéro fiable","Trusted number"));}else if(i==3){getSystemService(android.content.ClipboardManager.class).setPrimaryClip(ClipData.newPlainText(t("Numéro","Number"),raw));}else if(i==5){CallerBadge.report(this,raw,()->showRecords(history));}else if(i==6){editNote(raw,()->showRecords(history));}else{try{startActivity(new Intent(Intent.ACTION_INSERT,android.provider.CalendarContract.Events.CONTENT_URI).putExtra(android.provider.CalendarContract.Events.TITLE,t("Rappeler ","Call back ")+raw));}catch(RuntimeException e){Ui.toast(this,t("Calendrier indisponible","Calendar unavailable"));}}}).show();
    }
    @Override public void onBackPressed(){if(setupMode){if(!waiting)advanceSetup();}else if(tab!=0)home();else super.onBackPressed();}
}