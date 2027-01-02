import java.nio.file.*;
import java.util.zip.*;
import org.objectweb.asm.*;
class JvmInterfaces {
  public static void main(String[] args) throws Exception {
    Path out=Paths.get(args[1]);
    try(ZipFile jar=new ZipFile(args[0])){
      for (var entry:java.util.Collections.list(jar.entries())){
        if(!entry.getName().endsWith(".class"))continue;
        ClassReader cr=new ClassReader(jar.getInputStream(entry));
        if((cr.getAccess() & Opcodes.ACC_INTERFACE)==0 || cr.readShort(6)>=52)continue;
        ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_FRAMES){
          protected String getCommonSuperClass(String a,String b){return "java/lang/Object";}
        };
        cr.accept(new ClassVisitor(Opcodes.ASM9,writer){
          public void visit(int v,int access,String name,String sig,String sup,String[] i){
            super.visit(52,access,name,sig,sup,i);
          }
        },ClassReader.SKIP_FRAMES);
        Path path=out.resolve(entry.getName());
        Files.createDirectories(path.getParent());Files.write(path,writer.toByteArray());
      }
    }
  }
}
