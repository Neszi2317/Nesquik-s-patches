"""Run the actual patched adapter converted by dex2jar against JVM host doubles."""
from pathlib import Path
from string import Template
from subprocess import run
from tempfile import TemporaryDirectory
import sys
import os

layouts = {
    '2634921': 'u2b0 dr01 g360 i3p0 dwo0 q0c 11 b c zeu ix41 n1a0 R swq six tix a8p0',
    '2634919': 'm1b0 zr01 t260 f5p0 hyo0 d97 9 c d kdu ux41 l0a0 Y fwq bhx chx y9p0',
    '2634920': 'j3b0 it01 w560 y6p0 qzo0 ijd 13 d e lgu d051 t1s U gzq vjx wjx qbp0',
}
fields = 'composer key local provider actions capture tag sink message model role resources lookup context item event quote'
version, adapter, kotlin, asm = sys.argv[1:]
symbols = dict(zip(fields.split(), layouts[version].split(), strict=True))
src = Template(r"""
import java.util.*;
import kotlin.jvm.functions.*;
class $key {}
class $local extends $key {}
class $provider { public static $local b = new $local(); }
interface $context {}
class $composer implements $context {
    Object scope;
    public Object l($key key) { assert key == $provider.b; return scope; }
}
class $actions { public Function2<Object,Object,Object> c; }
class $capture implements Function2<Object,Object,Object> {
    public byte a = $tag;
    public Object $sink, $message;
    public Object invoke(Object a, Object b) { throw new AssertionError("Unexpected action"); }
}
class $role { public static $role c = new $role(); }
class $model { $role role; public $role c() { return role; } }
class $resources {
    public static String $lookup($context ctx, int id) {
        assert id == 0x7f131854;
        return "Ajouter au chat";
    }
}
record $item(String id, String label) {}
record $event(String a, String b) {}
record $quote(String value) {}
class TestSelection {
    public static void main(String[] args) {
        var ctx = new $composer();
        var ask = new $item("ask_chatgpt", "Demander à ChatGPT");
        var old = List.of(ask);
        var delegated = new ArrayList<Object>();
        var draft = new ArrayList<Object>();
        Function1<Object,Object> original = delegated::add;
        assert NesQuote.bind(ctx, old, original) == null;
        var scope = new $actions();
        ctx.scope = scope;
        assert NesQuote.bind(ctx, old, original) == null;
        var capture = new $capture();
        scope.c = capture;
        var model = new $model();
        capture.$message = model;
        model.role = $role.c;
        assert NesQuote.bind(ctx, old, original) == null;
        capture.$sink = (Function1<Object,Object>)draft::add;
        model.role = new $role();
        assert NesQuote.bind(ctx, old, original) == null;
        model.role = $role.c;
        capture.a++;
        assert NesQuote.bind(ctx, old, original) == null;
        capture.a--;
        var action = NesQuote.bind(ctx, old, original);
        assert action != null;
        assert action.actions.equals(List.of(new $item("neszi_add_to_chat", "Ajouter au chat"), ask));
        assert old.size() == 1 && action.actions.get(1) == ask;
        var other = new ArrayList<Object>();
        capture.$sink = (Function1<Object,Object>)other::add;
        var second = NesQuote.bind(ctx, old, original);
        assert second.actions.size() == 2;
        for (String id : List.of("ask_chatgpt", "copy", "future")) {
            var event = new $event(id, "exemple");
            action.invoke(event);
            assert delegated.get(delegated.size()-1) == event;
        }
        assert draft.isEmpty();
        action.invoke(new $event("neszi_add_to_chat", "  \n "));
        action.invoke(new $event("neszi_add_to_chat", null));
        assert draft.isEmpty();
        for (String text : List.of("  abc\n\ndef  ", "# Titre\n- a\n- b", "~~~java\nint i;\n~~~",
                "été 🧪 مثال".repeat(8192))) {
            action.invoke(new $event("neszi_add_to_chat", text));
            assert draft.remove(0).equals(new $quote(text));
            assert draft.isEmpty() && other.isEmpty();
        }
        second.invoke(new $event("neszi_add_to_chat", "autre"));
        assert other.equals(List.of(new $quote("autre"))) && draft.isEmpty() && delegated.size()==3;
    }
}
""").substitute(symbols)
with TemporaryDirectory() as work:
    source = Path(work) / 'TestSelection.java'
    source.write_text(src)
    cp = os.pathsep.join((work, adapter, kotlin))
    run(['javac', '-proc:none', '-cp', cp, '-d', work, str(source)], check=True)
    run(["java", "-cp", cp + os.pathsep + asm, str(Path(__file__).with_name("Frames.java")), adapter, work], check=True)
    run(['java', '-ea', '-Xverify:all', '-cp', cp, 'TestSelection'], check=True)
    print(version, 'OK: menu order, guards, delegation, blank, multi-paragraph, Markdown, code, Unicode, isolation')
