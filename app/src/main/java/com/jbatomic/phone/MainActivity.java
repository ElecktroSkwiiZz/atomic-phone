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
    EditText number; LinearLayout root;
    String t(String f,String e){return Ui.t(f,e);}
    TelecomManager telecom(){return getSystemService(TelecomManager.class);}
    boolean allowed(String p){return checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED;}
    boolean role(String r){RoleManager m=getSystemService(RoleManager.class);return m.isRoleAvailable(r)&&m.isRoleHeld(r);}
    void requestRole(String r){RoleManager m=getSystemService(RoleManager.class);if(m.isRoleAvailable(r)&&!m.isRoleHeld(r))startActivityForResult(m.createRequestRoleIntent(r),11);else Ui.toast(this,t("Rôle déjà actif ou indisponible","Role active or unavailable"));}
    @Override public void onCreate(Bundle b){super.onCreate(b);home();readIntent(getIntent());}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);home();readIntent(i);}
    void readIntent(Intent i){if(i!=null&&i.getData()!=null&&"tel".equals(i.getData().getScheme()))number.setText(i.getData().getSchemeSpecificPart());}
    void home(){
        root=Ui.root(this); ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.ic_atomic_phone);root.addView(logo,new LinearLayout.LayoutParams(-1,Ui.dp(this,82)));
        Ui.title(this,root,"ATOMIC Phone");Ui.label(this,root,"JB Atomic Industries • 0.1.0 alpha",13);
        number=new EditText(this);number.setSingleLine();number.setInputType(android.text.InputType.TYPE_CLASS_PHONE);number.setTextColor(Ui.TEXT);number.setHint(t("Numéro de téléphone","Phone number"));root.addView(number);
        String[] keys={"1","2","3","4","5","6","7","8","9","*","0","#"};
        for(int row=0;row<4;row++){LinearLayout line=new LinearLayout(this);root.addView(line);for(int col=0;col<3;col++){String k=keys[row*3+col];Button b=Ui.button(this,line,k,()->number.append(k));LinearLayout.LayoutParams p=(LinearLayout.LayoutParams)b.getLayoutParams();p.width=0;p.weight=1;b.setLayoutParams(p);}}
        Ui.button(this,root,t("Effacer","Backspace"),()->{int n=number.length();if(n>0)number.getText().delete(n-1,n);});
        Ui.button(this,root,t("Appeler / choisir SIM ou eSIM","Call / choose SIM or eSIM"),this::chooseLine);
        Ui.button(this,root,t("Contacts","Contacts"),()->showRecords(false));
        Ui.button(this,root,t("Historique","Recents"),()->showRecords(true));
        Ui.button(this,root,"ATOMIC Shield",this::shield);
        Ui.button(this,root,"ATOMIC Recorder",()->new AlertDialog.Builder(this).setTitle("ATOMIC Recorder").setMessage(t("Non disponible dans cette alpha. Android limite la capture téléphonique. Aucun audio n’est enregistré.","Not available in this alpha. Android restricts call capture. No audio is recorded.")).setPositiveButton("OK",null).show());
        Ui.button(this,root,t("Paramètres et autorisations","Settings and permissions"),this::settings);
    }
    void settings(){root=Ui.root(this);Ui.title(this,root,t("Configuration expérimentale","Experimental setup"));
        Ui.label(this,root,t("Gardez votre application habituelle disponible. Ne testez pas sur une ligne critique.","Keep your stock dialer available. Do not test on a critical line."),15);
        Ui.button(this,root,t("Téléphone par défaut (test uniquement)","Default phone (test only)"),()->new AlertDialog.Builder(this).setTitle(t("Version expérimentale","Experimental build")).setMessage(t("Les appels réels n’ont pas encore été validés. Continuer uniquement sur un appareil de test.","Real calls have not been validated. Continue on a test device only.")).setNegativeButton(t("Annuler","Cancel"),null).setPositiveButton(t("Continuer","Continue"),(d,w)->requestRole(RoleManager.ROLE_DIALER)).show());
        Ui.button(this,root,t("Autorisations Android","Android permissions"),()->{ArrayList<String> p=new ArrayList<>(Arrays.asList(Manifest.permission.CALL_PHONE,Manifest.permission.READ_PHONE_STATE,Manifest.permission.READ_CONTACTS));if(role(RoleManager.ROLE_DIALER))p.add(Manifest.permission.READ_CALL_LOG);if(Build.VERSION.SDK_INT>=33)p.add(Manifest.permission.POST_NOTIFICATIONS);requestPermissions(p.toArray(new String[0]),12);});
        if(Build.VERSION.SDK_INT>=34)Ui.button(this,root,t("Autorisation écran d’appel","Full-screen call permission"),()->startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,Uri.parse("package:"+getPackageName()))));
        Ui.button(this,root,t("Retour","Back"),this::home);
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
        String perm=history?Manifest.permission.READ_CALL_LOG:Manifest.permission.READ_CONTACTS;
        if(history&&!role(RoleManager.ROLE_DIALER)){Ui.toast(this,t("Historique réservé au téléphone par défaut","Recents require default phone role"));return;}
        if((history && checkSelfPermission(Manifest.permission.READ_CALL_LOG)!=PackageManager.PERMISSION_GRANTED)
            || (!history && checkSelfPermission(Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED)){
            requestPermissions(new String[]{perm},14);return;
        }
        root=Ui.root(this);Ui.title(this,root,history?t("Historique","Recents"):t("Contacts","Contacts"));Ui.button(this,root,t("Retour","Back"),this::home);
        Uri uri=history?CallLog.Calls.CONTENT_URI:ContactsContract.CommonDataKinds.Phone.CONTENT_URI;
        String name=history?CallLog.Calls.CACHED_NAME:ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME;
        String num=history?CallLog.Calls.NUMBER:ContactsContract.CommonDataKinds.Phone.NUMBER;
        try(Cursor c=getContentResolver().query(uri,new String[]{name,num},null,null,history?CallLog.Calls.DATE+" DESC":name+" ASC")){
            int count=0;while(c!=null&&c.moveToNext()&&count++<150){String label=c.getString(0),n=c.getString(1);if(n==null)continue;Ui.button(this,root,(label==null||label.isEmpty()?"":label+" · ")+n,()->{home();number.setText(n);});}
        }catch(SecurityException e){Ui.label(this,root,t("Autorisation refusée","Permission denied"),16);}
        catch(RuntimeException e){Ui.label(this,root,t("Accès indisponible","Access unavailable"),16);}
    }
    void shield(){
        root=Ui.root(this);Ui.title(this,root,"ATOMIC Shield");SharedPreferences p=getSharedPreferences("shield",MODE_PRIVATE);
        Ui.button(this,root,t("Activer le rôle de filtrage","Enable screening role"),()->requestRole(RoleManager.ROLE_CALL_SCREENING));
        Switch enabled=new Switch(this);enabled.setText(t("Filtrage local","Local screening"));enabled.setChecked(p.getBoolean("enabled",false));root.addView(enabled);enabled.setOnCheckedChangeListener((v,b)->p.edit().putBoolean("enabled",b).apply());
        Switch prefixes=new Switch(this);prefixes.setText(t("Bloquer les préfixes automatisés FR","Block French automated prefixes"));prefixes.setChecked(p.getBoolean("prefixes",false));root.addView(prefixes);prefixes.setOnCheckedChangeListener((v,b)->p.edit().putBoolean("prefixes",b).apply());
        Ui.label(this,root,t("Ces préfixes peuvent aussi correspondre à des appels légitimes. Désactivé par défaut.","These prefixes may include legitimate calls. Off by default."),14);
        EditText entry=new EditText(this);entry.setInputType(android.text.InputType.TYPE_CLASS_PHONE);entry.setHint(t("Numéro à bloquer","Number to block"));root.addView(entry);
        Ui.button(this,root,t("Ajouter à la liste noire","Add to block list"),()->{String n=ShieldRules.normalize(entry.getText().toString());if(n.length()<7){Ui.toast(this,t("Numéro invalide","Invalid number"));return;}Set<String>s=new HashSet<>(p.getStringSet("blocked",Collections.emptySet()));s.add(n);p.edit().putStringSet("blocked",s).apply();shield();});
        for(String n:new TreeSet<>(p.getStringSet("blocked",Collections.emptySet())))Ui.button(this,root,n+"  ×",()->new AlertDialog.Builder(this).setMessage(t("Débloquer ce numéro ?","Unblock this number?")).setNegativeButton(t("Annuler","Cancel"),null).setPositiveButton("OK",(d,w)->{Set<String>s=new HashSet<>(p.getStringSet("blocked",Collections.emptySet()));s.remove(n);p.edit().putStringSet("blocked",s).apply();shield();}).show());
        Ui.button(this,root,t("Retour","Back"),this::home);
    }
    @Override public void onBackPressed(){home();}
}