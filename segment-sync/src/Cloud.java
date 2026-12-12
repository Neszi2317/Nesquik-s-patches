package fr.nesquik.sync;

import android.app.*;
import android.content.*;
import android.os.*;
import android.text.InputType;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import java.text.DateFormat;

/** Single-flight sync. Host adapters run on the main thread. All HTTP and key operations run off it. */
public final class Cloud implements Application.ActivityLifecycleCallbacks {
    public interface Local {
        Map<String,String> snapshot();
        void replace(Map<String,String> rows) throws Exception;
        String normalize(String value);
    }
    private static Cloud instance;
    private final Local local;
    private final SharedPreferences state;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Runnable periodic=()->sync(false);
    private volatile int generation;
    private boolean running,queued,failed;
    private boolean foreground=true;
    private long last;
    private Session session;
    private Cloud(Context c,Local local) {
        this.local=local;
        Context app=c.getApplicationContext();
        state=app.getSharedPreferences("nesquik.sync.v1",0);
        if(app instanceof Application)((Application)app).registerActivityLifecycleCallbacks(this);
    }
    public static void start(Context c,Local adapter) {
        if(c==null || instance!=null || Build.VERSION.SDK_INT<23)return;
        instance=new Cloud(c,adapter);
        instance.sync(false);
    }
    public static void pull(){
        if(instance!=null && SystemClock.elapsedRealtime()-instance.last>5000)instance.sync(false);
    }
    public static void changed(){if(instance!=null)instance.sync(true);}
    private void sync(boolean urgent){
        if(!state.contains("session"))return;
        if(running){queued|=urgent;return;}
        running=true;
        main.removeCallbacks(periodic);
        int epoch=generation;
        String encrypted=state.getString("session","");
        String saved=state.getString("base","null");
        Map<String,String> snapshot=local.snapshot();
        last=SystemClock.elapsedRealtime();
        worker.execute(()->{
            try{
                if(epoch!=generation)return;
                Session active=session;
                if(active==null)active=Session.open(encrypted);
                final Session user=active;
                String oldToken=user.refresh;
                Replica base=Replica.decode(saved,local::normalize);
                Replica next=Remote.exchange((path,data,tag)->{
                    if(epoch!=generation)throw new InterruptedException();
                    return user.request(path,data,tag);
                },base,snapshot,local::normalize);
                String encoded=next.revision.isEmpty()?"null":next.encode();
                String key=oldToken.equals(user.refresh)?encrypted:user.seal();
                Map<String,String> after=next.visible();
                main.post(()->{
                    if(epoch!=generation)return;
                    session=user;
                    try{
                        Map<String,String> live=local.snapshot();
                        // Preserve edits made during an in-flight request, including deletions.
                        if(!live.equals(snapshot)){
                            Set<String> ids=new HashSet<>(live.keySet());ids.addAll(snapshot.keySet());
                            for(String id:ids)if(!Objects.equals(snapshot.get(id),live.get(id))){
                                if(live.containsKey(id))after.put(id,live.get(id));else after.remove(id);
                            }
                            queued=true;
                        }
                        if(!after.equals(live))local.replace(after);
                        state.edit().putString("base",encoded).putString("session",key)
                            .putLong("last",System.currentTimeMillis()).apply();
                        done(true);
                    }catch(Exception e){done(false);}
                });
            }catch(Exception e){main.post(()->{if(epoch==generation)done(false);});}
        });
    }
    private void done(boolean ok){
        failed=!ok; running=false;
        if(queued){queued=false;sync(true);}
        else if(foreground)main.postDelayed(periodic,ok?30000:90000);
    }

    private static EditText entry(LinearLayout layout,String hint,boolean secret){
        EditText e=new EditText(layout.getContext());
        e.setHint(hint);e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT|(secret?InputType.TYPE_TEXT_VARIATION_PASSWORD:InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS));
        if(Build.VERSION.SDK_INT>=26)e.setImportantForAutofill(2);
        layout.addView(e);return e;
    }
    public static void settings(Activity a){
        if(instance==null){Toast.makeText(a,"Android 6 ou supérieur requis",Toast.LENGTH_SHORT).show();return;}
        instance.show(a);
    }
    private void show(Activity a){
        AlertDialog.Builder ui=new AlertDialog.Builder(a,android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("Synchroniser mes appareils").setNegativeButton("Fermer",null);
        if(state.contains("session")){
            long time=state.getLong("last",0);
            String date=time==0?"Aucune mise à jour":DateFormat.getDateTimeInstance().format(new Date(time));
            ui.setMessage((running?"En cours…":failed?"Échec. Vérifie le réseau, le compte et les règles.":"Connecté")+"\n"+date+
                    "\nSynchronisation à l’ouverture, après chaque modification et toutes les 30 s au premier plan.")
                .setPositiveButton("Actualiser",(d,i)->sync(true))
                .setNeutralButton("Déconnecter",(d,i)->{
                    generation++;session=null;running=false;queued=false;failed=false;
                    main.removeCallbacks(periodic);
                    state.edit().remove("session").remove("last").apply();
                    Toast.makeText(a,"Déconnecté. Listes locales conservées.",Toast.LENGTH_SHORT).show();
                }).show();
            return;
        }
        ScrollView scroll=new ScrollView(ui.getContext());
        LinearLayout form=new LinearLayout(ui.getContext());
        form.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(20*a.getResources().getDisplayMetrics().density);
        form.setPadding(pad,0,pad,0);scroll.addView(form);
        TextView info=new TextView(form.getContext());
        info.setText("Projet Firebase personnel. Utilise le même compte dédié sur chaque appareil. Tes listes locales seront fusionnées avec celles de ce compte.");
        form.addView(info);
        EditText url=entry(form,"URL Realtime Database",false), api=entry(form,"Clé Web publique",false);
        EditText mail=entry(form,"E-mail du compte Firebase",false),pass=entry(form,"Mot de passe dédié",true);
        AlertDialog d=ui.setView(scroll).setPositiveButton("Connecter",null).show();
        d.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        d.getButton(-1).setOnClickListener(v->{
            String host=url.getText().toString().trim(),key=api.getText().toString().trim();
            String email=mail.getText().toString().trim(),password=pass.getText().toString();
            v.setEnabled(false); info.setText("Connexion…");
            worker.execute(()->{
                try{
                    Session user=Session.login(host,key,email,password);
                    String encrypted=user.seal();
                    main.post(()->{
                        if(!d.isShowing() || a.isFinishing())return;
                        generation++;session=user;
                        String scope=user.host+"/"+user.uid;
                        SharedPreferences.Editor change=state.edit();
                        if(!scope.equals(state.getString("scope","")))change.remove("base");
                        change.putString("scope",scope).putString("session",encrypted).apply();
                        d.dismiss();sync(true);
                        Toast.makeText(a,"Compte connecté",Toast.LENGTH_SHORT).show();
                    });
                }catch(Exception e){main.post(()->{
                    v.setEnabled(true);
                    info.setText("Connexion impossible. Vérifie URL, clé Web, compte, réseau et règles Firebase.");
                });}
            });
        });
    }
    public void onActivityResumed(Activity a){foreground=true;pull();if(!running && state.contains("session")){main.removeCallbacks(periodic);main.postDelayed(periodic,30000);}}
    public void onActivityPaused(Activity a){foreground=false;main.removeCallbacks(periodic);}
    public void onActivityCreated(Activity a,Bundle b){}
    public void onActivityStarted(Activity a){}
    public void onActivityStopped(Activity a){}
    public void onActivitySaveInstanceState(Activity a,Bundle b){}
    public void onActivityDestroyed(Activity a){}
}
