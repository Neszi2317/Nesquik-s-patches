import java.nio.ByteBuffer;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile;
import com.android.tools.smali.dexlib2.iface.instruction.*;
import com.android.tools.smali.dexlib2.iface.reference.StringReference;

// Read DEX references directly, including classes relocated during the Morphe rebuild.
class VerifyGlass {
    static Set<String> read(String apk,Set<String> refs,Set<String> hooks,String shader) throws Exception {
        var classes=new HashSet<String>();
        try(var zip=new ZipFile(apk)) {
            for(var entry:Collections.list(zip.entries())){
                if(!entry.getName().matches("classes[0-9]*\\.dex"))continue;
                var dex=new DexBackedDexFile(Opcodes.forApi(35), ByteBuffer.wrap(zip.getInputStream(entry).readAllBytes()));
                for(var cls:dex.getClasses()){
                    String type=cls.getType();
                    if(!classes.add(type))throw new AssertionError("Duplicate "+type);
                    if(refs==null)continue;
                    boolean app=Set.of("Lfgd1;","Lj4q0;","Lcml0;","Ltz91;","Lmwp1;","Lvx30;","Leiy0;","Lxvf1;","Lzvf1;","Ln21;").contains(type)||type.equals("Luwm0;")||type.equals("Lvqw0;")||type.equals("Lio/sentry/compose/e;")||
                        type.equals("Landroidx/compose/ui/platform/AndroidComposeView;");
                    if(!app&&!type.startsWith("LNes"))continue;
                    for(var m:cls.getMethods()){
                        if(m.getImplementation()==null)continue;
                        for(var i:m.getImplementation().getInstructions()){
                            if(!(i instanceof ReferenceInstruction r))continue;
                            String ref=r.getReference().toString();
                            if(app && ref.startsWith("LNesGlass;->")){
                                String hook=type+"->"+m.getName()+" "+ref.split("\\(")[0];
                                if(type.equals("Lxvf1;")){
                                    int n=1;while(hooks.contains(hook+"#"+n))n++;
                                    hook+="#"+n;
                                }
                                if(!hooks.add(hook))throw new AssertionError("Repeated "+hook);
                            }
                            if(!app){
                                if(r.getReference() instanceof StringReference s && s.getString().equals(shader))refs.add("exact shader");
                                if(ref.matches("L(java/net|okhttp3|android/net|android/media/projection)/.*")||
                                    ref.contains("Landroid/view/PixelCopy;")||ref.contains("Landroid/content/ClipboardManager;"))
                                    throw new AssertionError("Unexpected extension dependency "+ref);
                                if(ref.length()<512)refs.add(ref);
                            }
                        }
                    }
                }
            }
        }
        return classes;
    }
    public static void main(String[] args)throws Exception{
        var original=read(args[0],null,null,null);
        var refs=new HashSet<String>();var hooks=new HashSet<String>();
        var output=read(args[1],refs,hooks,Files.readString(Path.of(args[2])));
        if(!output.containsAll(original))throw new AssertionError("Missing classes");
        output.removeAll(original);
        if(output.size()!=10+(args.length>3?1:0) || !output.stream().allMatch(s->s.startsWith("LNes")))
            throw new AssertionError(output);
        if(!hooks.equals(Set.of("Lfgd1;->d LNesGlass;->composer","Lj4q0;->j LNesGlass;->composer",
            "Lcml0;->h LNesGlass;->topPill","Ltz91;->b LNesGlass;->dotComposer","Lmwp1;->c LNesGlass;->dotButton",
            "Lvx30;->e LNesGlass;->dotName","Lvqw0;->Y0 LNesGlass;->marker","Luwm0;->b LNesGlass;->tabs","Luwm0;->b LNesGlass;->install",
            "Leiy0;->invoke LNesGlass;->popup","Ln21;->invoke LNesGlass;->dotButton",
            "Lxvf1;->invoke LNesGlass;->topControl#1","Lxvf1;->invoke LNesGlass;->topControl#2",
            "Lxvf1;->invoke LNesGlass;->topControl#3","Lzvf1;->e LNesGlass;->topControl",
            "Lio/sentry/compose/e;->a LNesGlass;->decorate",
            "Landroidx/compose/ui/platform/AndroidComposeView;->dispatchTouchEvent LNesGlass;->touch")))
            throw new AssertionError(hooks);
        for(String item:List.of("exact shader","Ly28;->invoke()Ljava/lang/Object;","setBackdropRenderEffect","Lcwm0;->a:Lmqz;","Lqji0;->a()V","Le33;->a:Landroid/graphics/Canvas;",
            "Landroid/graphics/RenderEffect;->createRuntimeShaderEffect(Landroid/graphics/RuntimeShader;Ljava/lang/String;)Landroid/graphics/RenderEffect;",
            "Lkotlin/jvm/functions/Function1;->invoke(Ljava/lang/Object;)Ljava/lang/Object;"))
            if(!refs.contains(item))throw new AssertionError(item);
        System.out.println(args[1]+": "+original.size()+" original classes retained, "+output.size()+
            " additions. Exact shader, 17 hooks, native draw and navigation references OK. No direct network, clipboard, screen capture or PixelCopy in extension.");
    }
}
