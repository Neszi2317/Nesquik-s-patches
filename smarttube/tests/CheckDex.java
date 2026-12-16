import com.android.tools.smali.dexlib2.*;
import com.android.tools.smali.dexlib2.iface.*;
import com.android.tools.smali.dexlib2.iface.instruction.*;
import com.android.tools.smali.dexlib2.iface.reference.*;
import java.util.*;
import java.io.File;
public class CheckDex {
    public static void main(String[] args) throws Exception {
        var dex = DexFileFactory.loadDexContainer(new File(args[0]), Opcodes.forApi(34));
        Map<String,ClassDef> classes = new HashMap<>();
        for(String file : dex.getDexEntryNames())
            for(ClassDef c : dex.getEntry(file).getDexFile().getClasses())
                if (classes.put(c.getType(),c)!=null) throw new AssertionError(c);
        String ext="Lfr/nesquik/tv/";
        Map<String,Integer> hooks=new TreeMap<>();
        Set<String> links=new TreeSet<>();
        for(ClassDef c:classes.values()){
            boolean ours=c.getType().startsWith(ext);
            for(Method m:c.getMethods()) {
                var body=m.getImplementation();
                if(body==null) continue;
                for(var ins:body.getInstructions()){
                    if(!(ins instanceof ReferenceInstruction ref) || !(ref.getReference() instanceof MethodReference call))continue;
                    String owner=call.getDefiningClass(),name=call.getName();
                    if(!ours && owner.startsWith(ext))hooks.merge(name,1,Integer::sum);
                    if(ours && (owner.startsWith("Ljava/net/") || owner.contains("firebase") || owner.contains("nesquik/sync"))) throw new AssertionError(call);
                    if(ours && name.matches("setVolume|setPlayWhenReady|seekTo|setSpeed|pause|setVideoSurface|release"))throw new AssertionError(call);
                    if(ours && owner.startsWith("Lcom/") || !ours && owner.startsWith(ext))links.add(call.toString());
                }
            }
        }
        for(String link:links) {
            String[] parts=link.split("->");
            boolean found=false;
            for(ClassDef c=classes.get(parts[0]);c!=null;c=classes.get(c.getSuperclass()))
                for(Method m:c.getMethods()) if(m.toString().equals(c.getType()+"->"+parts[1]))found=true;
            if(!found)throw new AssertionError(link);
        }
        System.out.println(hooks+" "+links.size()+" resolved links");
        if(!hooks.equals(Map.of("attach",1,"detach",1,"event",4,"seek",1,"append",1,"video",1,"thumbnail",1,"markers",1)))
            throw new AssertionError(hooks);
    }
}
