import com.android.tools.smali.dexlib2.DexFileFactory;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.iface.*;
import com.android.tools.smali.dexlib2.iface.instruction.*;
import com.android.tools.smali.dexlib2.iface.reference.*;
import java.io.File;
import java.util.*;

/** Regression for R8's reused low parameter register in Coil's ImageRequest ctor.
 * Compare the exact stock constructor flow; reject entry rewrites, scratch clobbers,
 * changed native stores, or incorrectly typed helper results. Not an ART launch test. */
class CoilCtorAudit {
 static final String ROOT="Lapp/morphe/extension/newx/profileimages/ProfileImages;";
 static final String O="Ljava/lang/Object;", S="Ljava/lang/String;";
 static void require(boolean value,String what){if(!value)throw new AssertionError(what);}
 static ClassDef owner(String apk,String type) throws Exception {
  var z=DexFileFactory.loadDexContainer(new File(apk),Opcodes.getDefault());
  for(String e:z.getDexEntryNames())for(ClassDef c:z.getEntry(e).getDexFile().getClasses())if(c.getType().equals(type))return c;
  throw new AssertionError("Missing class "+type);
 }
 static Method ctor(ClassDef c){List<Method> matches=new ArrayList<>();for(Method m:c.getMethods())if(m.getName().equals("<init>")&&m.getParameterTypes().size()>20&&m.getParameterTypes().get(0).toString().equals("Landroid/content/Context;")&&m.getParameterTypes().get(1).toString().equals(O))matches.add(m);require(matches.size()==1,"Unique Coil ctor");return matches.get(0);}
 static List<Instruction> code(Method m){List<Instruction> x=new ArrayList<>();m.getImplementation().getInstructions().forEach(x::add);return x;}
 static String ref(Instruction i){return i instanceof ReferenceInstruction r?r.getReference().toString():"";}
 static List<Integer> regs(Instruction i){if(i instanceof RegisterRangeInstruction r){List<Integer> x=new ArrayList<>();for(int k=0;k<r.getRegisterCount();k++)x.add(r.getStartRegister()+k);return x;}if(i instanceof FiveRegisterInstruction r)return List.of(r.getRegisterC(),r.getRegisterD(),r.getRegisterE(),r.getRegisterF(),r.getRegisterG()).subList(0,r.getRegisterCount());if(i instanceof TwoRegisterInstruction r)return List.of(r.getRegisterA(),r.getRegisterB());if(i instanceof OneRegisterInstruction r)return List.of(r.getRegisterA());return List.of();}
 static String fingerprint(Instruction i){return i.getOpcode()+" "+regs(i)+" "+ref(i);}
 static Method helper(ClassDef c,MethodReference ref){for(Method m:c.getMethods())if(m.toString().equals(ref.toString()))return m;throw new AssertionError("Missing helper "+ref);}
 static void verifyHelper(ClassDef c,MethodReference ref,String field,String dataField){
  require(ref.getParameterTypes().size()==2&&ref.getParameterTypes().get(0).toString().equals(c.getType())&&ref.getParameterTypes().get(1).toString().equals(field)&&ref.getReturnType().equals(field),"Typed helper signature "+ref);
  List<Instruction> h=code(helper(c,ref));
  require(h.get(0).getOpcode().name().equals("IGET_OBJECT")&&ref(h.get(0)).equals(dataField),"Helper reads initialized data");
  require(ref(h.get(1)).startsWith(ROOT+"->"),"Helper delegates to filter");
  require(h.get(2).getOpcode().name().equals("MOVE_RESULT_OBJECT"),"Helper receives object");
  require(h.get(h.size()-1).getOpcode().name().equals("RETURN_OBJECT"),"Helper returns object");
  if(!field.equals(S))require(h.size()==5&&h.get(3).getOpcode().name().equals("CHECK_CAST")&&ref(h.get(3)).equals(field),"Placeholder has exact field type");
 }
 public static void main(String[] args)throws Exception {
  ClassDef stock=owner(args[0],args[2]), patched=owner(args[1],args[2]);Method orig=ctor(stock),fixed=ctor(patched);
  List<Instruction> a=code(orig),b=code(fixed);require(orig.getImplementation().getRegisterCount()==fixed.getImplementation().getRegisterCount(),"No constructor register expansion");
  require(a.get(0).getOpcode().name().equals("INVOKE_DIRECT")&&b.get(0).getOpcode().name().equals("INVOKE_DIRECT"),"Initialize Object first");
  int j=0, hooks=0,keys=0,placeholders=0;String dataField=null;
  for(int i=0;i<a.size();i++){
   Instruction source=a.get(i);require(j<b.size(),"Missing native instruction "+i);
   Instruction current=b.get(j);
   if(!fingerprint(source).equals(fingerprint(current))){
    require(source.getOpcode().name().equals("IPUT_OBJECT"),"Hook inserted before non-store "+fingerprint(source));
    require(current.getOpcode().name().startsWith("INVOKE_STATIC")&&current instanceof ReferenceInstruction,"Unexpected instruction: "+fingerprint(current));
    FieldReference f=(FieldReference)((ReferenceInstruction)source).getReference(); MethodReference m=(MethodReference)((ReferenceInstruction)current).getReference();
    int value=((TwoRegisterInstruction)source).getRegisterA(),receiver=((TwoRegisterInstruction)source).getRegisterB();
    require(value!=receiver,"Never overwrite this");
    if(m.getDefiningClass().equals(ROOT)&&m.getName().equals("substitute")){
     require(f.getType().equals(O)&&regs(current).equals(List.of(value))&&dataField==null,"Data only at its Object store");dataField=f.toString();
    }else{
     require(dataField!=null&&m.getDefiningClass().equals(patched.getType()),"Data initialized before cache or placeholder");
     require(regs(current).equals(List.of(receiver,value)),"Use exactly this and field value, no scratch");
     if(m.getName().equals("nesquikProfileCacheKey")){require(f.getType().equals(S),"Cache key is String");keys++;}
     else if(m.getName().equals("nesquikProfilePlaceholder")){require(f.getType().startsWith("L")&&!f.getType().equals(S),"Placeholder field type");placeholders++;}
     else throw new AssertionError("Unexpected helper "+m);
     verifyHelper(patched,m,f.getType(),dataField);
    }
    require(j+2<b.size()&&b.get(j+1).getOpcode().name().equals("MOVE_RESULT_OBJECT")&&regs(b.get(j+1)).equals(List.of(value)),"Only rewrite field's own source immediately before store");
    require(fingerprint(source).equals(fingerprint(b.get(j+2))),"Native field store remains exact");
    System.out.println("PASS store "+f+" source=v"+value+" at stock index "+i);j+=2;hooks++;
   }
   require(fingerprint(source).equals(fingerprint(b.get(j))),"Original instruction unchanged "+i);j++;
  }
  require(j==b.size()&&hooks==4&&keys==2&&placeholders==1,"Exactly four store-local hooks and no other mutations");
  System.out.println("PASS all "+a.size()+" stock instructions intact; four store-local hooks; original register count "+orig.getImplementation().getRegisterCount());
 }
}
