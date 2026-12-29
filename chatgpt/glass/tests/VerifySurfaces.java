import java.nio.ByteBuffer;
import java.util.*;
import java.util.zip.ZipFile;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile;
import com.android.tools.smali.dexlib2.iface.instruction.*;

// Check native call targets and their argument registers on the actual rebuilt DEX.
class VerifySurfaces {
    static final Set<String> owners=Set.of("Leiy0;","Liiy0;","Lqsq1;","Lxvf1;","Ln21;",
        "Lzvf1;","Lvx30;","Ltz91;","Lfgd1;","Lj4q0;","Lxo0;","Lix30;");
    static Map<String,List<String>> calls(String path,boolean patched) throws Exception {
        Map<String,List<String>> out=new TreeMap<>();
        int wrapped=0;
        try(var z=new ZipFile(path)){
            for(var e:Collections.list(z.entries())){
                if(!e.getName().matches("classes[0-9]*\\.dex"))continue;
                var dex=new DexBackedDexFile(Opcodes.forApi(35),ByteBuffer.wrap(z.getInputStream(e).readAllBytes()));
                for(var c:dex.getClasses())if(owners.contains(c.getType())){
                    for(var m:c.getMethods()){
                        if(m.getImplementation()==null)continue;
                        var list=new ArrayList<String>();
                        out.put(m.toString(),list);
                        int mod=-1;
                        boolean result=false;
                        for(var i:m.getImplementation().getInstructions()){
                            if(result){
                                if(!i.getOpcode().name.equals("move-result-object")||
                                    ((OneRegisterInstruction)i).getRegisterA()!=mod)throw new AssertionError(m);
                                result=false;continue;
                            }
                            if(mod>=0){
                                var call=(RegisterRangeInstruction)i;
                                String name=((ReferenceInstruction)i).getReference().toString();
                                if(!name.startsWith("Lnbd;->") || mod!=call.getStartRegister()+
                                    (name.startsWith("Lnbd;->c(")?0:1))throw new AssertionError(m);
                                mod=-1;
                            }
                            if(!i.getOpcode().name.startsWith("invoke-"))continue;
                            String ref=((ReferenceInstruction)i).getReference().toString();
                            if(ref.startsWith("LNesGlass;->")){
                                var r=(RegisterRangeInstruction)i;
                                if(!patched||r.getRegisterCount()!=1)throw new AssertionError(m);
                                mod=r.getStartRegister();result=true;wrapped++;continue;
                            }
                            String regs="";
                            if(i instanceof RegisterRangeInstruction r)regs=r.getStartRegister()+"+"+r.getRegisterCount();
                            if(i instanceof FiveRegisterInstruction r)regs=List.of(r.getRegisterC(),r.getRegisterD(),
                                r.getRegisterE(),r.getRegisterF(),r.getRegisterG()).subList(0,r.getRegisterCount()).toString();
                            list.add(i.getOpcode().name+" "+ref+" "+regs);
                        }
                        if(mod>=0)throw new AssertionError(m);
                    }
                }
            }
        }
        if(patched&&wrapped!=10)throw new AssertionError(wrapped);
        return out;
    }
    public static void main(String[] args)throws Exception{
        var before=calls(args[0],false);
        for(int i=1;i<args.length;i++){
            var after=calls(args[i],true);
            if(!before.equals(after))throw new AssertionError("Native calls changed in "+args[i]);
            System.out.println(args[i]+" retained "+after.values().stream().mapToInt(List::size).sum()+
                " native call sites and argument registers in "+after.size()+" methods. 10 surface modifiers verified.");
        }
    }
}
