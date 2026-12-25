import java.nio.file.*;
import java.util.zip.ZipFile;
import org.objectweb.asm.*;

// dex2jar 2.4 omits JVM stack map frames. Regenerate them on the test class only.
class Frames {
    public static void main(String[] args) throws Exception {
        try (var jar = new ZipFile(args[0])) {
            var reader = new ClassReader(jar.getInputStream(jar.getEntry("NesQuote.class")));
            var writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
            reader.accept(writer, ClassReader.SKIP_FRAMES);
            Files.write(Path.of(args[1], "NesQuote.class"), writer.toByteArray());
        }
    }
}
