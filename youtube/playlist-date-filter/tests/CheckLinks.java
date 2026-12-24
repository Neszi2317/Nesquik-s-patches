import com.android.tools.smali.dexlib2.*;import com.android.tools.smali.dexlib2.iface.*;import com.android.tools.smali.dexlib2.iface.instruction.*;import com.android.tools.smali.dexlib2.iface.reference.*;import java.io.*;import java.util.*;
class CheckLinks{
 public static void main(String[] args)throws Exception{
 for(String v:args){
 Map<String,ClassDef> classes=new HashMap<>();
 for(String part:List.of("yt"+v,"shared"+v,"shared-youtube"+v,"runtime"))for(ClassDef c:DexFileFactory.loadDexFile(new File(part+".dex"),Opcodes.forApi(35)).getClasses())classes.put(c.getType(),c);
 int count=0;Set<String> missing=new TreeSet<>();
 for(ClassDef c:DexFileFactory.loadDexFile(new File("runtime.dex"),Opcodes.forApi(35)).getClasses())for(Method m:c.getMethods())if(m.getImplementation()!=null)for(Instruction i:m.getImplementation().getInstructions()){
 if(!(i instanceof ReferenceInstruction r))continue;
 if(r.getReference() instanceof MethodReference ref && ref.getDefiningClass().startsWith("Lapp/morphe/extension/")){
 boolean found=false;
 for(ClassDef cls=classes.get(ref.getDefiningClass());cls!=null;cls=classes.get(cls.getSuperclass())){
 if("Ljava/lang/Enum;".equals(cls.getSuperclass())&&ref.getName().equals("ordinal")&&ref.getReturnType().equals("I")&&ref.getParameterTypes().isEmpty()){found=true;break;}
 for(Method mm:cls.getMethods())if(mm.getName().equals(ref.getName())&&mm.getReturnType().equals(ref.getReturnType())&&mm.getParameterTypes().equals(ref.getParameterTypes())){found=true;break;}
 if(found)break;}
 if(!found)missing.add(ref.toString());else count++;
 }else if(r.getReference() instanceof FieldReference ref && ref.getDefiningClass().startsWith("Lapp/morphe/extension/")){
 boolean found=false;for(ClassDef cls=classes.get(ref.getDefiningClass());cls!=null;cls=classes.get(cls.getSuperclass())){for(Field ff:cls.getFields())if(ff.getName().equals(ref.getName())&&ff.getType().equals(ref.getType())){found=true;break;}if(found)break;}
 if(!found)missing.add(ref.toString());else count++;
 }
 }
 System.out.println(v+": linked "+count+" references, missing "+missing);if(!missing.isEmpty())throw new AssertionError(missing);
 }
 }
}
