import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.MethodModel;
import java.lang.reflect.AccessFlag;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipFile;

/// Finds mod classes that extend a final library class or override a final library method. The development
/// Minecraft jar has its final modifiers stripped, so such code runs in development and game tests but fails
/// to load in production with an IncompatibleClassChangeError.
/// usage: java tools/FinalScan.java <class dir>[:<class dir>...] <library jar>...
public class FinalScan {
    record Info(String superName, boolean isFinal, Map<String, Integer> methods, boolean library) {}

    static final Map<String, Info> classes = new HashMap<>();

    static void add(byte[] bytes, boolean library) {
        ClassModel model = ClassFile.of().parse(bytes);
        String name = model.thisClass().asInternalName();
        if (library && classes.containsKey(name)) return;
        Map<String, Integer> methods = new HashMap<>();
        for (MethodModel method : model.methods())
            methods.put(method.methodName().stringValue() + method.methodType().stringValue(), method.flags().flagsMask());
        classes.put(name, new Info(model.superclass().map(c -> c.asInternalName()).orElse(null),
            model.flags().has(AccessFlag.FINAL), methods, library));
    }

    public static void main(String[] args) throws Exception {
        for (String dir : args[0].split(":")) try (var paths = Files.walk(Path.of(dir))) {
            for (Path path : paths.filter(p -> p.toString().endsWith(".class")).toList()) add(Files.readAllBytes(path), false);
        }
        for (int i = 1; i < args.length; i++) try (ZipFile zip = new ZipFile(args[i])) {
            for (var entry : Collections.list(zip.entries()))
                if (entry.getName().endsWith(".class") && !entry.getName().startsWith("META-INF"))
                    add(zip.getInputStream(entry).readAllBytes(), true);
        }
        int problems = 0;
        for (var own : classes.entrySet()) {
            Info info = own.getValue();
            if (info.library) continue;
            Info parent = classes.get(info.superName);
            if (parent != null && parent.library && parent.isFinal) {
                System.out.println(own.getKey() + " extends final " + info.superName);
                problems++;
            }
            for (var method : info.methods.entrySet()) {
                if (method.getKey().startsWith("<") || (method.getValue() & (ClassFile.ACC_STATIC | ClassFile.ACC_PRIVATE)) != 0) continue;
                for (String ancestor = info.superName; ancestor != null; ) {
                    Info a = classes.get(ancestor);
                    if (a == null) break;
                    Integer flags = a.methods.get(method.getKey());
                    if (a.library && flags != null && (flags & ClassFile.ACC_FINAL) != 0
                        && (flags & (ClassFile.ACC_STATIC | ClassFile.ACC_PRIVATE)) == 0) {
                        System.out.println(own.getKey() + " overrides final " + ancestor + "." + method.getKey());
                        problems++;
                    }
                    ancestor = a.superName;
                }
            }
        }
        if (problems > 0) System.exit(1);
    }
}
