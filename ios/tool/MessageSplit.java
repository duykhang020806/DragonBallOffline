import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Iterator;
import java.util.List;
import java.util.TreeSet;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LookupSwitchInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TableSwitchInsnNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Tách hàm nhận gói tin x.x9xs.x3u4(xcor) thành nhiều hàm, mỗi mã gói tin một hàm.
 * Để nguyên thì TeaVM chép phần cuối hàm vào từng chỗ có thể tạm dừng, thành một hàm JavaScript có hơn 19.000 khối catch. Lần đầu có
 * exception trong hàm đó, JavaScriptCore (iOS, macOS) phải phân tích cả hàm và game đứng hàng chục giây, ví dụ lúc mở bảng
 * Pha lê hóa trang bị. Mỗi hàm con là bản sao của hàm gốc, chỉ bỏ các nhánh dành cho mã khác nên cách chạy không đổi.
 */
final class MessageSplit {
   static final String CLASS = "x/x9xs", METHOD = "x3u4(Lx/xcor;)V";
   private static final String MESSAGE = "x/xcor";
   /** Số lệnh switch theo mã gói tin trong hàm gốc; khác đi nghĩa là game đã đổi, cần xem lại. */
   private static final int SWITCHES = 2;
   /** Số hàm con đã tạo. */
   static int parts;

   private MessageSplit() {
   }

   /** Nơi ghi một hàm con, nhận tên hàm. */
   interface Sink {
      MethodVisitor open(String name);
   }

   /** Ghi các hàm con ra sink, rồi ghi vào out hàm gốc mới chỉ còn việc chọn hàm con. */
   static void apply(MethodNode m, MethodVisitor out, Sink sink) throws IOException {
      TreeSet<Integer> ids = new TreeSet<>();
      List<LookupSwitchInsnNode> all = switches(m);
      if (all.size() != SWITCHES) {
         throw new IOException("message split: expected " + SWITCHES + " switches on the message id, found " + all.size());
      }
      for (LookupSwitchInsnNode s : all) {
         ids.addAll(s.keys);
      }
      int[] keys = new int[ids.size()];
      Label[] to = new Label[keys.length];
      Label other = new Label();
      out.visitCode();
      out.visitVarInsn(Opcodes.ALOAD, 1);
      out.visitFieldInsn(Opcodes.GETFIELD, MESSAGE, "x3u4", "B");
      int n = 0;
      for (int id : ids) {
         keys[n] = id;
         to[n++] = new Label();
      }
      out.visitLookupSwitchInsn(other, keys, to);
      for (int i = 0; i <= keys.length; i++) {
         Integer id = i < keys.length ? (Integer) keys[i] : null;
         String name = m.name + "_" + (id == null ? "other" : id < 0 ? "m" + -id : "" + id);
         part(m, id).accept(sink.open(name));
         parts++;
         out.visitLabel(id == null ? other : to[i]);
         out.visitVarInsn(Opcodes.ALOAD, 0);
         out.visitVarInsn(Opcodes.ALOAD, 1);
         out.visitMethodInsn(Opcodes.INVOKESPECIAL, CLASS, name, m.desc, false);
         out.visitInsn(Opcodes.RETURN);
      }
      out.visitMaxs(2, 2);
      out.visitEnd();
   }

   /** Bản sao của hàm gốc, các switch theo mã gói tin chỉ còn nhánh của id (null: chỉ còn nhánh mặc định). */
   private static MethodNode part(MethodNode m, Integer id) {
      MethodNode c = new MethodNode(Opcodes.ASM9, m.access, m.name, m.desc, null, m.exceptions.toArray(new String[0]));
      m.accept(c);
      for (LookupSwitchInsnNode s : switches(c)) {
         int k = id == null ? -1 : s.keys.indexOf(id);
         LabelNode go = k < 0 ? null : s.labels.get(k);
         s.keys.clear();
         s.labels.clear();
         if (go != null) {
            s.keys.add(id);
            s.labels.add(go);
         }
      }
      prune(c);
      return c;
   }

   /** Các switch lấy giá trị từ xcor.x3u4: đọc thẳng ngay trước switch, hoặc qua biến được gán đúng một lần trước đó. */
   private static List<LookupSwitchInsnNode> switches(MethodNode m) {
      List<LookupSwitchInsnNode> r = new ArrayList<>();
      for (AbstractInsnNode i : m.instructions) {
         if (i instanceof LookupSwitchInsnNode && isMessageId(i.getPrevious())) {
            r.add((LookupSwitchInsnNode) i);
         }
      }
      return r;
   }

   private static boolean isMessageId(AbstractInsnNode v) {
      if (v != null && v.getOpcode() == Opcodes.ILOAD) {
         // Cùng một đoạn thẳng: lùi tới lệnh gán biến, gặp nhãn hay lệnh nhảy thì thôi
         int var = ((VarInsnNode) v).var;
         do {
            v = v.getPrevious();
         } while (v != null && !(v instanceof JumpInsnNode) && !(v.getOpcode() == Opcodes.ISTORE && ((VarInsnNode) v).var == var));
         v = v != null && v.getOpcode() == Opcodes.ISTORE ? v.getPrevious() : null;
      }
      if (v == null || v.getOpcode() != Opcodes.GETFIELD) {
         return false;
      }
      FieldInsnNode f = (FieldInsnNode) v;
      AbstractInsnNode from = v.getPrevious();
      return f.owner.equals(MESSAGE) && f.name.equals("x3u4") && f.desc.equals("B")
         && from != null && from.getOpcode() == Opcodes.ALOAD && ((VarInsnNode) from).var == 1;
   }

   /** Bỏ các lệnh không còn đường tới và các khối try đã rỗng. */
   private static void prune(MethodNode m) {
      InsnList code = m.instructions;
      BitSet live = new BitSet(code.size());
      ArrayDeque<AbstractInsnNode> todo = new ArrayDeque<>();
      todo.add(code.getFirst());
      boolean more = true;
      while (more) {
         while (!todo.isEmpty()) {
            walk(code, todo.poll(), live, todo);
         }
         more = false;
         for (TryCatchBlockNode t : m.tryCatchBlocks) {
            int h = code.indexOf(t.handler);
            if (!live.get(h) && covers(code, t, live)) {
               todo.add(t.handler);
               more = true;
            }
         }
      }
      for (Iterator<TryCatchBlockNode> t = m.tryCatchBlocks.iterator(); t.hasNext();) {
         if (!covers(code, t.next(), live)) {
            t.remove();
         }
      }
      AbstractInsnNode[] a = code.toArray();
      for (int i = 0; i < a.length; i++) {
         if (!live.get(i) && !(a[i] instanceof LabelNode)) {
            code.remove(a[i]);
         }
      }
      m.localVariables = null;
   }

   private static void walk(InsnList code, AbstractInsnNode i, BitSet live, ArrayDeque<AbstractInsnNode> todo) {
      for (; i != null && !live.get(code.indexOf(i)); i = i.getNext()) {
         live.set(code.indexOf(i));
         int op = i.getOpcode();
         if (i instanceof JumpInsnNode) {
            todo.add(((JumpInsnNode) i).label);
         } else if (i instanceof LookupSwitchInsnNode) {
            todo.add(((LookupSwitchInsnNode) i).dflt);
            todo.addAll(((LookupSwitchInsnNode) i).labels);
         } else if (i instanceof TableSwitchInsnNode) {
            todo.add(((TableSwitchInsnNode) i).dflt);
            todo.addAll(((TableSwitchInsnNode) i).labels);
         }
         if (op == Opcodes.GOTO || op == Opcodes.LOOKUPSWITCH || op == Opcodes.TABLESWITCH || op == Opcodes.ATHROW
            || op >= Opcodes.IRETURN && op <= Opcodes.RETURN) {
            return;
         }
      }
   }

   /** Khối try còn ít nhất một lệnh thật sự chạy tới. */
   private static boolean covers(InsnList code, TryCatchBlockNode t, BitSet live) {
      int end = code.indexOf(t.end);
      for (int i = live.nextSetBit(code.indexOf(t.start)); i >= 0 && i < end; i = live.nextSetBit(i + 1)) {
         if (code.get(i).getOpcode() >= 0) {
            return true;
         }
      }
      return false;
   }
}
