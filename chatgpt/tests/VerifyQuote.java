import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile;
import com.android.tools.smali.dexlib2.iface.instruction.*;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.zip.ZipFile;

// Regression test for 2634921. Read the actual dex output, including relocated classes.
public class VerifyQuote {
    static Map<Integer,String> read(String apk, Set<String> names) throws Exception {
        var result = new TreeMap<Integer,String>();
        try (var zip = new ZipFile(apk)) {
            for (var entry : Collections.list(zip.entries())) {
                if (!entry.getName().matches("classes[0-9]*\\.dex")) continue;
                try (var in = zip.getInputStream(entry)) {
                    var dex = new DexBackedDexFile(Opcodes.forApi(35), ByteBuffer.wrap(in.readAllBytes()));
                    for (var c : dex.getClasses()) {
                        if (!names.add(c.getType())) throw new AssertionError("Duplicate " + c.getType());
                        if (!c.getType().equals("Lrxq1;")) continue;
                        for (var m : c.getMethods()) {
                            if (!m.getName().equals("a") || m.getParameterTypes().size() != 9) continue;
                            int pc = 0;
                            for (var i : m.getImplementation().getInstructions()) {
                                String s = i.getOpcode().name;
                                if (i instanceof OneRegisterInstruction r) s += " " + r.getRegisterA();
                                if (i instanceof TwoRegisterInstruction r) s += " " + r.getRegisterB();
                                if (i instanceof ThreeRegisterInstruction r) s += " " + r.getRegisterC();
                                if (i instanceof FiveRegisterInstruction r)
                                    s += List.of(r.getRegisterC(), r.getRegisterD(), r.getRegisterE(),
                                            r.getRegisterF(), r.getRegisterG()).subList(0, r.getRegisterCount());
                                if (i instanceof RegisterRangeInstruction r) s += " " + r.getStartRegister() + "+" + r.getRegisterCount();
                                if (i instanceof ReferenceInstruction r) s += " " + r.getReference();
                                if (i instanceof WideLiteralInstruction r) s += " #" + r.getWideLiteral();
                                if (i instanceof OffsetInstruction r) s += " @" + (pc + r.getCodeOffset());
                                if (result.put(pc, s) != null) throw new AssertionError("Ambiguous method");
                                pc += i.getCodeUnits();
                            }
                        }
                    }
                }
            }
        }
        return result;
    }

    static int shift(int pc) { return pc < 185 ? pc : pc + 2; }

    // Execute the straight-line eligibility block on synthetic register values only.
    static boolean eligible(Map<Integer,String> code, boolean id, boolean enabled, boolean sink) {
        var registers = new boolean[16];
        registers[1] = id;
        registers[3] = enabled;
        registers[4] = sink;
        int pc = 183;
        for (int step = 0; step < 6; step++) {
            var fields = code.get(pc).split(" ");
            if (fields[0].equals("sget-object")) return registers[10];
            int operand = Integer.parseInt(fields[1].replace("@", ""));
            switch (fields[0]) {
                case "if-eqz", "if-nez" -> pc = registers[operand] == fields[0].equals("if-nez")
                        ? Integer.parseInt(fields[2].substring(1)) : pc + 2;
                case "const/4" -> { registers[operand] = fields[2].equals("#1"); pc++; }
                case "move" -> { registers[operand] = registers[Integer.parseInt(fields[2])]; pc++; }
                case "goto" -> pc = operand;
                default -> throw new AssertionError("Unexpected opcode");
            }
        }
        throw new AssertionError("Missing exit");
    }

    public static void main(String[] args) throws Exception {
        var a = new HashSet<String>();
        var b = new HashSet<String>();
        var before = read(args[0], a);
        var after = read(args[1], b);
        if (!b.remove("LNesQuote;") || !a.equals(b) || a.size() != 101001) throw new AssertionError("Class set changed");
        if (!"if-eqz 1 @189".equals(before.get(183)) || !"if-eqz 3 @189".equals(before.get(185)))
            throw new AssertionError("Wrong baseline");
        var expected = new TreeMap<Integer,String>();
        before.forEach((pc, s) -> {
            int target = s.indexOf(" @");
            if (target >= 0) s = s.substring(0, target) + " @" + shift(Integer.parseInt(s.substring(target + 2)));
            expected.put(shift(pc), s);
        });
        expected.put(183, "if-eqz 4 @191");
        expected.put(185, "if-nez 1 @189");
        if (!expected.equals(after)) throw new AssertionError("Unexpected instruction change in quote menu");
        for (int mask = 0; mask < 8; mask++) {
            boolean id = (mask & 1) != 0, enabled = (mask & 2) != 0, sink = (mask & 4) != 0;
            if (eligible(before, id, enabled, sink) != (id && enabled)
                    || eligible(after, id, enabled, sink) != (sink && (id || enabled)))
                throw new AssertionError("Unexpected eligibility for mask " + mask);
        }
        System.out.println("Eight input combinations passed on both DEX blocks.");
        System.out.println(a.size() + " unique classes. Native menu matches expected edit (" + after.size() + " instructions).");
    }
}
