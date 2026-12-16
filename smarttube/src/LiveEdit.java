package fr.nesquik.tv;

import android.app.*;
import android.content.Context;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import java.util.List;

/** A draft is always tied to the video selected in the playback panel. */
final class LiveEdit {
    final String id;
    final Activity host;
    final long at;
    AlertDialog editor;

    LiveEdit(String id, Activity host,long position){
        this.id=id;
        this.host=host;
        this.at=position;
    }

    static boolean launch(AppDialogPresenter presenter,String id){
        Mask m=Mask.forVideo(id);
        if(m==null || !m.valid())return false;
        Activity host=m.activity();
        if(host==null || host.isFinishing() || host.isDestroyed())return false;
        LiveEdit live=new LiveEdit(id,host,m.position());
        // Closing the native panel lets SmartTube restore zoom and video gravity.
        presenter.closeDialog();
        host.getWindow().getDecorView().postDelayed(()->{
            if(host.isFinishing() || host.isDestroyed())return;
            if(live.surface()==null){Actions.message(host,"La vidéo a changé");return;}
            Editor.open(host,id,live);
        },220);
        return true;
    }

    View surface(){
        Mask m=Mask.forVideo(id);
        return m!=null && m.valid() && m.activity()==host ? m.surface() : null;
    }

    void here(EditText field){
        List<Segments.Range> rows;
        try {rows=Segments.rows(field.getText().toString(),false);}
        catch(IllegalArgumentException ex){
            field.requestFocus();
            field.setError("MAX".equals(ex.getMessage())?"Liste trop longue":"Plage invalide à la ligne "+ex.getMessage());
            return;
        }
        Mask m=Mask.forVideo(id);
        if(m==null || surface()==null){Actions.message(host,"La vidéo a changé");return;}
        int match=-1;
        for(int i=0;i<rows.size();i++){
            Segments.Range r=rows.get(i);
            if(r.start<=at && at<r.end){
                match=i;
                if(r.zone!=null)break;
            }
        }
        int index=match;
        long duration=m.duration();
        long end=duration>0 ? Math.min(at+10000,duration) : at+10000;
        if(index<0 && end<=at){Actions.message(host,"Fin de la vidéo");return;}
        Segments.Range draft=index>=0 ? rows.get(index) : new Segments.Range(at,end,false);
        edit(field,draft.zone,zone->{
            Segments.Range changed=new Segments.Range(draft.start,draft.end,false,zone);
            if(index<0)rows.add(changed);else rows.set(index,changed);
            Actions.update(field,rows);
            field.setSelection(field.length());
            Actions.message(host,"Zone ajoutée · Vérifie les horaires puis enregistre");
        });
    }

    static void edit(EditText field,Segments.Zone initial,ZoneEditor.Result result){
        if(!(field.getTag() instanceof LiveEdit)){
            ZoneEditor.open(field.getContext(),initial,result);
            return;
        }
        LiveEdit live=(LiveEdit)field.getTag();
        View surface=live.surface();
        if(surface==null){ Actions.message(live.host,"La vidéo a changé");return; }
        InputMethodManager keyboard=(InputMethodManager)live.host.getSystemService(Context.INPUT_METHOD_SERVICE);
        if(keyboard!=null)keyboard.hideSoftInputFromWindow(field.getWindowToken(),0);
        live.editor.hide();
        ZoneEditor.onVideo(live,surface,initial,result);
    }
}
