package libbytebeat;

import java.util.ArrayList;
import java.util.List;

/**
 * Bytebeat formula compiler and evaluator.
 *
 * Supports JavaScript-style expressions: + - * / % **, bitwise
 * (&amp; | ^ ~ &lt;&lt; &gt;&gt; &gt;&gt;&gt;), comparisons, logic (&& || !),
 * ternary (?:), parentheses, decimal/hexadecimal/binary/octal numbers,
 * math functions and constants. Spaces, TABS, line breaks, and
 * // and /* *\/ comments are ignored.
 */
final class Expr {
    private Expr() {}

    // ------------------------------------------------------------------ Ctx
    static final class Ctx {
        double t;
        double sr = 8000.0;
        double time;
        private long rngState = 0x2545F4914F6CDD1DL;

        double random() {
            // 64-bit LCG, deterministic per context.
            rngState = rngState * 6364136223846793005L + 1442695040888963407L;
            return (rngState >>> 11) * (1.0 / 9007199254740992.0);
        }
    }

    // ----------------------------------------------------------------- Node
    abstract static class Node {
        abstract double eval(Ctx c);
    }

    static final class Const extends Node {
        final double v;
        Const(double v) { this.v = v; }
        @Override double eval(Ctx c) { return v; }
    }

    static final class VarT extends Node {
        @Override double eval(Ctx c) { return c.t; }
    }

    static final class VarSr extends Node {
        @Override double eval(Ctx c) { return c.sr; }
    }

    static final class VarTime extends Node {
        @Override double eval(Ctx c) { return c.time; }
    }

    // --------------------------------------------------------------- opcodes
    private static final int OP_ADD = 1, OP_SUB = 2, OP_MUL = 3, OP_DIV = 4, OP_MOD = 5, OP_POW = 6;
    private static final int OP_BAND = 7, OP_BOR = 8, OP_BXOR = 9, OP_SHL = 10, OP_SHR = 11, OP_USHR = 12;
    private static final int OP_EQ = 13, OP_NE = 14, OP_LT = 15, OP_LE = 16, OP_GT = 17, OP_GE = 18;
    private static final int OP_LAND = 19, OP_LOR = 20;

    private static final int U_POS = 1, U_NEG = 2, U_NOT = 3, U_BNOT = 4;

    private static final int F_SIN = 1, F_COS = 2, F_TAN = 3, F_ASIN = 4, F_ACOS = 5, F_ATAN = 6,
            F_ATAN2 = 7, F_SINH = 8, F_COSH = 9, F_TANH = 10, F_ABS = 11, F_FLOOR = 12,
            F_CEIL = 13, F_ROUND = 14, F_TRUNC = 15, F_FRAC = 16, F_SQRT = 17, F_CBRT = 18,
            F_POW = 19, F_EXP = 20, F_LOG = 21, F_LOG2 = 22, F_LOG10 = 23, F_MIN = 24,
            F_MAX = 25, F_HYPOT = 26, F_SIGN = 27, F_CLAMP = 28, F_MIX = 29, F_INT = 30,
            F_I32 = 31, F_IMUL = 32, F_RANDOM = 33, F_SAW = 34, F_TRI = 35, F_HZ = 36,
            F_MIDI = 37;

    static int toInt32(double d) {
        if (!Double.isFinite(d)) return 0;
        double t = d < 0 ? Math.ceil(d) : Math.floor(d);
        double mod = t % 4294967296.0;
        if (mod < 0) mod += 4294967296.0;
        return (int) (long) mod;
    }

    private static boolean truthy(double v) {
        return v != 0.0 && !Double.isNaN(v);
    }

    static final class Unary extends Node {
        final int op;
        final Node a;
        Unary(int op, Node a) { this.op = op; this.a = a; }
        @Override double eval(Ctx c) {
            double x = a.eval(c);
            switch (op) {
                case U_POS: return x;
                case U_NEG: return -x;
                case U_NOT: return truthy(x) ? 0.0 : 1.0;
                case U_BNOT: return ~toInt32(x);
                default: return 0.0;
            }
        }
    }

    static final class Binary extends Node {
        final int op;
        final Node a, b;
        Binary(int op, Node a, Node b) { this.op = op; this.a = a; this.b = b; }

        @Override double eval(Ctx c) {
            switch (op) {
                case OP_ADD: return a.eval(c) + b.eval(c);
                case OP_SUB: return a.eval(c) - b.eval(c);
                case OP_MUL: return a.eval(c) * b.eval(c);
                case OP_DIV: return a.eval(c) / b.eval(c);
                case OP_MOD: return a.eval(c) % b.eval(c);
                case OP_POW: return Math.pow(a.eval(c), b.eval(c));
                case OP_BAND: return toInt32(a.eval(c)) & toInt32(b.eval(c));
                case OP_BOR: return toInt32(a.eval(c)) | toInt32(b.eval(c));
                case OP_BXOR: return toInt32(a.eval(c)) ^ toInt32(b.eval(c));
                case OP_SHL: return toInt32(a.eval(c)) << (toInt32(b.eval(c)) & 31);
                case OP_SHR: return toInt32(a.eval(c)) >> (toInt32(b.eval(c)) & 31);
                case OP_USHR: return (double) Integer.toUnsignedLong(toInt32(a.eval(c)) >>> (toInt32(b.eval(c)) & 31));
                case OP_EQ: return a.eval(c) == b.eval(c) ? 1.0 : 0.0;
                case OP_NE: return a.eval(c) != b.eval(c) ? 1.0 : 0.0;
                case OP_LT: return a.eval(c) < b.eval(c) ? 1.0 : 0.0;
                case OP_LE: return a.eval(c) <= b.eval(c) ? 1.0 : 0.0;
                case OP_GT: return a.eval(c) > b.eval(c) ? 1.0 : 0.0;
                case OP_GE: return a.eval(c) >= b.eval(c) ? 1.0 : 0.0;
                case OP_LAND: {
                    double x = a.eval(c);
                    return truthy(x) ? b.eval(c) : x;
                }
                case OP_LOR: {
                    double x = a.eval(c);
                    return truthy(x) ? x : b.eval(c);
                }
                default: return 0.0;
            }
        }
    }

    static final class Ternary extends Node {
        final Node cond, yes, no;
        Ternary(Node cond, Node yes, Node no) { this.cond = cond; this.yes = yes; this.no = no; }
        @Override double eval(Ctx c) {
            return truthy(cond.eval(c)) ? yes.eval(c) : no.eval(c);
        }
    }

    static final class Call extends Node {
        final int fn;
        final Node[] args;
        Call(int fn, Node[] args) { this.fn = fn; this.args = args; }

        @Override double eval(Ctx c) {
            switch (fn) {
                case F_SIN: return Math.sin(args[0].eval(c));
                case F_COS: return Math.cos(args[0].eval(c));
                case F_TAN: return Math.tan(args[0].eval(c));
                case F_ASIN: return Math.asin(args[0].eval(c));
                case F_ACOS: return Math.acos(args[0].eval(c));
                case F_ATAN: return Math.atan(args[0].eval(c));
                case F_ATAN2: return Math.atan2(args[0].eval(c), args[1].eval(c));
                case F_SINH: return Math.sinh(args[0].eval(c));
                case F_COSH: return Math.cosh(args[0].eval(c));
                case F_TANH: return Math.tanh(args[0].eval(c));
                case F_ABS: return Math.abs(args[0].eval(c));
                case F_FLOOR: return Math.floor(args[0].eval(c));
                case F_CEIL: return Math.ceil(args[0].eval(c));
                case F_ROUND: return Math.floor(args[0].eval(c) + 0.5);
                case F_TRUNC: {
                    double x = args[0].eval(c);
                    return x < 0 ? Math.ceil(x) : Math.floor(x);
                }
                case F_FRAC: {
                    double x = args[0].eval(c);
                    return x - Math.floor(x);
                }
                case F_SQRT: return Math.sqrt(args[0].eval(c));
                case F_CBRT: return Math.cbrt(args[0].eval(c));
                case F_POW: return Math.pow(args[0].eval(c), args[1].eval(c));
                case F_EXP: return Math.exp(args[0].eval(c));
                case F_LOG: return Math.log(args[0].eval(c));
                case F_LOG2: return Math.log(args[0].eval(c)) / Math.log(2.0);
                case F_LOG10: return Math.log10(args[0].eval(c));
                case F_MIN: {
                    double m = args[0].eval(c);
                    for (int i = 1; i < args.length; i++) {
                        double v = args[i].eval(c);
                        if (Double.isNaN(v)) return Double.NaN;
                        if (v < m) m = v;
                    }
                    return m;
                }
                case F_MAX: {
                    double m = args[0].eval(c);
                    for (int i = 1; i < args.length; i++) {
                        double v = args[i].eval(c);
                        if (Double.isNaN(v)) return Double.NaN;
                        if (v > m) m = v;
                    }
                    return m;
                }
                case F_HYPOT: {
                    double s = 0.0;
                    for (Node n : args) {
                        double v = n.eval(c);
                        s += v * v;
                    }
                    return Math.sqrt(s);
                }
                case F_SIGN: {
                    double x = args[0].eval(c);
                    return x > 0 ? 1.0 : (x < 0 ? -1.0 : x);
                }
                case F_CLAMP: {
                    double x = args[0].eval(c), lo = args[1].eval(c), hi = args[2].eval(c);
                    return Math.min(Math.max(x, lo), hi);
                }
                case F_MIX: {
                    double x = args[0].eval(c), y = args[1].eval(c), t = args[2].eval(c);
                    return x + (y - x) * t;
                }
                case F_INT: {
                    double x = args[0].eval(c);
                    return x < 0 ? Math.ceil(x) : Math.floor(x);
                }
                case F_I32: return toInt32(args[0].eval(c));
                case F_IMUL: return toInt32(args[0].eval(c)) * toInt32(args[1].eval(c));
                case F_RANDOM: return c.random();
                case F_SAW: {
                    double x = args[0].eval(c);
                    return 2.0 * (x - Math.floor(x)) - 1.0;
                }
                case F_TRI: {
                    double p = args[0].eval(c);
                    p = p - Math.floor(p);
                    return 1.0 - 4.0 * Math.abs(p - 0.5);
                }
                case F_HZ: {
                    double note = args[0].eval(c);
                    return 440.0 * Math.pow(2.0, (note - 69.0) / 12.0);
                }
                case F_MIDI: {
                    double hz = args[0].eval(c);
                    return 69.0 + 12.0 * (Math.log(hz / 440.0) / Math.log(2.0));
                }
                default: return 0.0;
            }
        }
    }

    private static Node constant(double v) { return new Const(v); }

    private static Node makeUnary(int op, Node a) {
        if (a instanceof Const) {
            double x = ((Const) a).v;
            switch (op) {
                case U_POS: return constant(x);
                case U_NEG: return constant(-x);
                case U_NOT: return constant(truthy(x) ? 0.0 : 1.0);
                case U_BNOT: return constant(~toInt32(x));
            }
        }
        return new Unary(op, a);
    }

    private static Node makeBinary(int op, Node a, Node b) {
        if (a instanceof Const && b instanceof Const) {
            Binary bin = new Binary(op, a, b);
            return constant(bin.eval(new Ctx()));
        }
        return new Binary(op, a, b);
    }

    private static Node makeTernary(Node c, Node a, Node b) {
        if (c instanceof Const) {
            return truthy(((Const) c).v) ? a : b;
        }
        return new Ternary(c, a, b);
    }

    private static Node makeCall(int fn, Node[] args) {
        if (fn != F_RANDOM) {
            boolean allConst = true;
            for (Node n : args) {
                if (!(n instanceof Const)) { allConst = false; break; }
            }
            if (allConst) {
                return constant(new Call(fn, args).eval(new Ctx()));
            }
        }
        return new Call(fn, args);
    }

    private static Node makeVarOrConst(String name) {
        if (name.equals("t") || name.equals("i") || name.equals("sample") || name.equals("n")) {
            return new VarT();
        }
        if (name.equals("sr") || name.equals("sampleRate") || name.equals("samplerate")) {
            return new VarSr();
        }
        if (name.equals("time") || name.equals("seconds")) {
            return new VarTime();
        }
        if (name.equals("PI") || name.equals("pi")) return constant(Math.PI);
        if (name.equals("TAU") || name.equals("tau")) return constant(Math.PI * 2.0);
        if (name.equals("E") || name.equals("e")) return constant(Math.E);
        if (name.equals("LN2")) return constant(Math.log(2.0));
        if (name.equals("LN10")) return constant(Math.log(10.0));
        if (name.equals("LOG2E")) return constant(1.0 / Math.log(2.0));
        if (name.equals("LOG10E")) return constant(Math.log10(Math.E));
        if (name.equals("SQRT2")) return constant(Math.sqrt(2.0));
        if (name.equals("SQRT1_2")) return constant(Math.sqrt(0.5));
        if (name.equals("Infinity")) return constant(Double.POSITIVE_INFINITY);
        if (name.equals("NaN")) return constant(Double.NaN);
        if (name.equals("true")) return constant(1.0);
        if (name.equals("false")) return constant(0.0);
        if (name.equals("null")) return constant(0.0);
        if (name.equals("undefined")) return constant(Double.NaN);
        return null;
    }

    private static int functionId(String name) {
        if (name.equals("sin")) return F_SIN;
        if (name.equals("cos")) return F_COS;
        if (name.equals("tan")) return F_TAN;
        if (name.equals("asin")) return F_ASIN;
        if (name.equals("acos")) return F_ACOS;
        if (name.equals("atan")) return F_ATAN;
        if (name.equals("atan2")) return F_ATAN2;
        if (name.equals("sinh")) return F_SINH;
        if (name.equals("cosh")) return F_COSH;
        if (name.equals("tanh")) return F_TANH;
        if (name.equals("abs")) return F_ABS;
        if (name.equals("floor")) return F_FLOOR;
        if (name.equals("ceil")) return F_CEIL;
        if (name.equals("round")) return F_ROUND;
        if (name.equals("trunc")) return F_TRUNC;
        if (name.equals("frac")) return F_FRAC;
        if (name.equals("sqrt")) return F_SQRT;
        if (name.equals("cbrt")) return F_CBRT;
        if (name.equals("pow")) return F_POW;
        if (name.equals("exp")) return F_EXP;
        if (name.equals("log") || name.equals("ln")) return F_LOG;
        if (name.equals("log2")) return F_LOG2;
        if (name.equals("log10")) return F_LOG10;
        if (name.equals("min")) return F_MIN;
        if (name.equals("max")) return F_MAX;
        if (name.equals("hypot")) return F_HYPOT;
        if (name.equals("sign") || name.equals("signum")) return F_SIGN;
        if (name.equals("clamp")) return F_CLAMP;
        if (name.equals("mix")) return F_MIX;
        if (name.equals("int")) return F_INT;
        if (name.equals("i32")) return F_I32;
        if (name.equals("imul")) return F_IMUL;
        if (name.equals("random") || name.equals("rand")) return F_RANDOM;
        if (name.equals("saw")) return F_SAW;
        if (name.equals("tri")) return F_TRI;
        if (name.equals("hz") || name.equals("midiToHz") || name.equals("note")) return F_HZ;
        if (name.equals("midi")) return F_MIDI;
        return 0;
    }

    private static String functionName(int fn) {
        switch (fn) {
            case F_SIN: return "sin";
            case F_COS: return "cos";
            case F_TAN: return "tan";
            case F_ASIN: return "asin";
            case F_ACOS: return "acos";
            case F_ATAN: return "atan";
            case F_ATAN2: return "atan2";
            case F_SINH: return "sinh";
            case F_COSH: return "cosh";
            case F_TANH: return "tanh";
            case F_ABS: return "abs";
            case F_FLOOR: return "floor";
            case F_CEIL: return "ceil";
            case F_ROUND: return "round";
            case F_TRUNC: return "trunc";
            case F_FRAC: return "frac";
            case F_SQRT: return "sqrt";
            case F_CBRT: return "cbrt";
            case F_POW: return "pow";
            case F_EXP: return "exp";
            case F_LOG: return "log";
            case F_LOG2: return "log2";
            case F_LOG10: return "log10";
            case F_MIN: return "min";
            case F_MAX: return "max";
            case F_HYPOT: return "hypot";
            case F_SIGN: return "sign";
            case F_CLAMP: return "clamp";
            case F_MIX: return "mix";
            case F_INT: return "int";
            case F_I32: return "i32";
            case F_IMUL: return "imul";
            case F_RANDOM: return "random";
            case F_SAW: return "saw";
            case F_TRI: return "tri";
            case F_HZ: return "hz";
            case F_MIDI: return "midi";
            default: return "?";
        }
    }

    // ----------------------------------------------------------- preprocess
    static String preprocess(String input) {
        if (input == null) throw new IllegalArgumentException("Formula bytebeat nula");
        String s = input;
        if (s.startsWith("\uFEFF")) s = s.substring(1);
        s = s.trim();

        if (s.length() >= 6 && s.startsWith("\"\"\"") && s.endsWith("\"\"\"")) {
            s = s.substring(3, s.length() - 3).trim();
        } else if (s.length() >= 2) {
            char a = s.charAt(0), b = s.charAt(s.length() - 1);
            if ((a == '"' && b == '"') || (a == '\'' && b == '\'')) {
                s = s.substring(1, s.length() - 1).trim();
            }
        }

        // function(t) { return ...; }
        String fn = s.replaceFirst(
                "(?s)^\\s*function\\s*\\([^)]*\\)\\s*\\{\\s*(?:return\\s+)?(.*?)\\s*;?\\s*\\}\\s*;?\\s*$",
                "$1");
        s = fn.trim();

        // t => ... / (t) => ...
        String arrow = s.replaceFirst(
                "(?s)^\\s*(?:\\(\\s*[A-Za-z_$][A-Za-z0-9_$]*\\s*\\)|[A-Za-z_$][A-Za-z0-9_$]*)\\s*=>\\s*(.*)$",
                "$1");
        s = arrow.trim();

        if (s.startsWith("return ") || s.startsWith("return\t")) {
            s = s.substring(6).trim();
        }

        while (s.endsWith(";")) {
            s = s.substring(0, s.length() - 1).trim();
        }
        if (s.isEmpty()) throw new IllegalArgumentException("Formula bytebeat vacia");
        return s;
    }

    static Node compile(String input) {
        String src = preprocess(input);
        return new Parser(src).parse();
    }

    // -------------------------------------------------------------- tokens
    private static final int T_NUM = 0, T_IDENT = 1, T_OP = 2, T_EOF = 3;

    private static final class Token {
        final int type;
        final String text;
        final double num;
        final int pos;

        Token(int type, String text, double num, int pos) {
            this.type = type;
            this.text = text;
            this.num = num;
            this.pos = pos;
        }
    }

    private static String location(String src, int pos) {
        int line = 1, col = 1;
        int end = Math.min(pos, src.length());
        for (int i = 0; i < end; i++) {
            if (src.charAt(i) == '\n') {
                line++;
                col = 1;
            } else {
                col++;
            }
        }
        return "line " + line + ", column " + col;
    }

    private static IllegalArgumentException err(String src, int pos, String message) {
        return new IllegalArgumentException(
                "Bytebeat formula error (" + location(src, pos) + "): " + message);
    }

    private static final class Lexer {
        final String src;
        int pos;
        private static final String[] MULTI_OPS = {
                ">>>", "===", "!==", "<<", ">>", "<=", ">=", "==", "!=", "&&", "||", "**"
        };
        private static final String SINGLE_OPS = "+-*/%&|^~!<>?:(),.;=";

        Lexer(String src) { this.src = src; }

        Token next() {
            int n = src.length();
            while (pos < n) {
                char c = src.charAt(pos);
                if (Character.isWhitespace(c) || c == '\uFEFF') { pos++; continue; }
                if (c == '/' && pos + 1 < n && src.charAt(pos + 1) == '/') {
                    pos += 2;
                    while (pos < n && src.charAt(pos) != '\n') pos++;
                    continue;
                }
                if (c == '/' && pos + 1 < n && src.charAt(pos + 1) == '*') {
                    int start = pos;
                    pos += 2;
                    boolean closed = false;
                    while (pos + 1 < n) {
                        if (src.charAt(pos) == '*' && src.charAt(pos + 1) == '/') {
                            pos += 2;
                            closed = true;
                            break;
                        }
                        pos++;
                    }
                    if (!closed) throw err(src, start, "unclosed /* comment");
                    continue;
                }
                break;
            }
            if (pos >= n) return new Token(T_EOF, "", 0, pos);

            int start = pos;
            char c = src.charAt(pos);

            if ((c >= '0' && c <= '9') || (c == '.' && pos + 1 < n
                    && src.charAt(pos + 1) >= '0' && src.charAt(pos + 1) <= '9')) {
                return readNumber(start);
            }

            if (Character.isLetter(c) || c == '_' || c == '$') {
                pos++;
                while (pos < n) {
                    char d = src.charAt(pos);
                    if (Character.isLetterOrDigit(d) || d == '_' || d == '$') pos++;
                    else break;
                }
                return new Token(T_IDENT, src.substring(start, pos), 0, start);
            }

            for (String op : MULTI_OPS) {
                if (src.startsWith(op, pos)) {
                    pos += op.length();
                    return new Token(T_OP, op, 0, start);
                }
            }
            if (SINGLE_OPS.indexOf(c) >= 0) {
                pos++;
                return new Token(T_OP, String.valueOf(c), 0, start);
            }
            throw err(src, start, "unrecognized character '" + c + "'");
        }

        private Token readNumber(int start) {
            int n = src.length();
            int p = pos;
            char c = src.charAt(p);
            if (c == '0' && p + 1 < n) {
                char x = src.charAt(p + 1);
                if (x == 'x' || x == 'X' || x == 'b' || x == 'B' || x == 'o' || x == 'O') {
                    int base = (x == 'x' || x == 'X') ? 16 : ((x == 'b' || x == 'B') ? 2 : 8);
                    p += 2;
                    double value = 0;
                    int digits = 0;
                    while (p < n) {
                        char d = src.charAt(p);
                        if (d == '_') { p++; continue; }
                        int dv = Character.digit(d, base);
                        if (dv < 0) break;
                        value = value * base + dv;
                        digits++;
                        p++;
                    }
                    if (digits == 0) throw err(src, start, "number has no digits");
                    pos = p;
                    return new Token(T_NUM, src.substring(start, pos), value, start);
                }
            }
            while (p < n) {
                char d = src.charAt(p);
                if ((d >= '0' && d <= '9') || d == '_') p++;
                else break;
            }
            if (p < n && src.charAt(p) == '.') {
                p++;
                while (p < n) {
                    char d = src.charAt(p);
                    if ((d >= '0' && d <= '9') || d == '_') p++;
                    else break;
                }
            }
            if (p < n && (src.charAt(p) == 'e' || src.charAt(p) == 'E')) {
                int save = p;
                p++;
                if (p < n && (src.charAt(p) == '+' || src.charAt(p) == '-')) p++;
                int expDigits = 0;
                while (p < n && src.charAt(p) >= '0' && src.charAt(p) <= '9') {
                    p++;
                    expDigits++;
                }
                if (expDigits == 0) {
                    p = save;
                    throw err(src, save, "invalid exponent");
                }
            }
            String text = src.substring(start, p).replace("_", "");
            double value;
            try {
                value = Double.parseDouble(text);
            } catch (NumberFormatException e) {
                throw err(src, start, "invalid number '" + text + "'");
            }
            pos = p;
            return new Token(T_NUM, src.substring(start, pos), value, start);
        }
    }

    // -------------------------------------------------------------- parser
    private static final class Parser {
        final String src;
        final Lexer lex;
        Token cur;

        Parser(String src) {
            this.src = src;
            this.lex = new Lexer(src);
            this.cur = lex.next();
        }

        void advance() { cur = lex.next(); }

        boolean isOp(String op) { return cur.type == T_OP && cur.text.equals(op); }

        boolean matchOp(String op) {
            if (isOp(op)) { advance(); return true; }
            return false;
        }

        void expectOp(String op) {
            if (!isOp(op)) {
                throw err(src, cur.pos, "expected '" + op + "' but found '"
                        + (cur.type == T_EOF ? "end of formula" : cur.text) + "'");
            }
            advance();
        }

        String expectIdent() {
            if (cur.type != T_IDENT) {
                throw err(src, cur.pos, "expected an identifier");
            }
            String s = cur.text;
            advance();
            return s;
        }

        Node parse() {
            Node n = parseTernary();
            while (matchOp(";")) { /* trailing separators */ }
            if (cur.type != T_EOF) {
                throw err(src, cur.pos, "unexpected token '" + cur.text + "'");
            }
            return n;
        }

        Node parseTernary() {
            Node cond = parseOr();
            if (matchOp("?")) {
                Node yes = parseTernary();
                expectOp(":");
                Node no = parseTernary();
                return makeTernary(cond, yes, no);
            }
            return cond;
        }

        Node parseOr() {
            Node n = parseAnd();
            while (matchOp("||")) n = makeBinary(OP_LOR, n, parseAnd());
            return n;
        }

        Node parseAnd() {
            Node n = parseBitOr();
            while (matchOp("&&")) n = makeBinary(OP_LAND, n, parseBitOr());
            return n;
        }

        Node parseBitOr() {
            Node n = parseBitXor();
            while (matchOp("|")) n = makeBinary(OP_BOR, n, parseBitXor());
            return n;
        }

        Node parseBitXor() {
            Node n = parseBitAnd();
            while (matchOp("^")) n = makeBinary(OP_BXOR, n, parseBitAnd());
            return n;
        }

        Node parseBitAnd() {
            Node n = parseEquality();
            while (matchOp("&")) n = makeBinary(OP_BAND, n, parseEquality());
            return n;
        }

        Node parseEquality() {
            Node n = parseRelational();
            while (true) {
                if (matchOp("==") || matchOp("===")) n = makeBinary(OP_EQ, n, parseRelational());
                else if (matchOp("!=") || matchOp("!==")) n = makeBinary(OP_NE, n, parseRelational());
                else return n;
            }
        }

        Node parseRelational() {
            Node n = parseShift();
            while (true) {
                if (matchOp("<")) n = makeBinary(OP_LT, n, parseShift());
                else if (matchOp("<=")) n = makeBinary(OP_LE, n, parseShift());
                else if (matchOp(">")) n = makeBinary(OP_GT, n, parseShift());
                else if (matchOp(">=")) n = makeBinary(OP_GE, n, parseShift());
                else return n;
            }
        }

        Node parseShift() {
            Node n = parseAdditive();
            while (true) {
                if (matchOp("<<")) n = makeBinary(OP_SHL, n, parseAdditive());
                else if (matchOp(">>>")) n = makeBinary(OP_USHR, n, parseAdditive());
                else if (matchOp(">>")) n = makeBinary(OP_SHR, n, parseAdditive());
                else return n;
            }
        }

        Node parseAdditive() {
            Node n = parseMultiplicative();
            while (true) {
                if (matchOp("+")) n = makeBinary(OP_ADD, n, parseMultiplicative());
                else if (matchOp("-")) n = makeBinary(OP_SUB, n, parseMultiplicative());
                else return n;
            }
        }

        Node parseMultiplicative() {
            Node n = parseUnary();
            while (true) {
                if (matchOp("*")) n = makeBinary(OP_MUL, n, parseUnary());
                else if (matchOp("/")) n = makeBinary(OP_DIV, n, parseUnary());
                else if (matchOp("%")) n = makeBinary(OP_MOD, n, parseUnary());
                else return n;
            }
        }

        Node parseUnary() {
            if (matchOp("+")) return makeUnary(U_POS, parseUnary());
            if (matchOp("-")) return makeUnary(U_NEG, parseUnary());
            if (matchOp("!")) return makeUnary(U_NOT, parseUnary());
            if (matchOp("~")) return makeUnary(U_BNOT, parseUnary());
            return parsePower();
        }

        Node parsePower() {
            Node left = parsePrimary();
            if (matchOp("**")) {
                Node right = parseUnary();
                return makeBinary(OP_POW, left, right);
            }
            return left;
        }

        Node parsePrimary() {
            if (cur.type == T_NUM) {
                Node n = constant(cur.num);
                advance();
                return n;
            }
            if (matchOp("(")) {
                Node n = parseTernary();
                expectOp(")");
                return n;
            }
            if (cur.type == T_IDENT) {
                String name = cur.text;
                advance();
                if (matchOp(".")) {
                    String member = expectIdent();
                    if (name.equals("Math") || name.equals("math")) {
                        name = member;
                        if (member.equals("PI")) return constant(Math.PI);
                        if (member.equals("E")) return constant(Math.E);
                        if (member.equals("LN2")) return constant(Math.log(2.0));
                        if (member.equals("LN10")) return constant(Math.log(10.0));
                        if (member.equals("LOG2E")) return constant(1.0 / Math.log(2.0));
                        if (member.equals("LOG10E")) return constant(Math.log10(Math.E));
                        if (member.equals("SQRT2")) return constant(Math.sqrt(2.0));
                        if (member.equals("SQRT1_2")) return constant(Math.sqrt(0.5));
                    } else {
                        throw err(src, cur.pos, "unknown property '" + name + "." + member + "'");
                    }
                }
                if (isOp("(")) {
                    int fn = functionId(name);
                    if (fn == 0) {
                        throw err(src, cur.pos, "unknown function '" + name + "'");
                    }
                    advance(); // (
                    List<Node> args = new ArrayList<>();
                    if (!isOp(")")) {
                        args.add(parseTernary());
                        while (matchOp(",")) {
                            args.add(parseTernary());
                        }
                    }
                    expectOp(")");
                    Node[] arr = args.toArray(new Node[0]);
                    validateArgs(fn, arr);
                    return makeCall(fn, arr);
                }
                Node v = makeVarOrConst(name);
                if (v != null) return v;
                if (functionId(name) != 0) {
                    throw err(src, cur.pos, "function '" + name + "' requires parentheses");
                }
                throw err(src, cur.pos, "unknown variable '" + name + "'");
            }
            if (cur.type == T_EOF) {
                throw err(src, cur.pos, "incomplete formula");
            }
            throw err(src, cur.pos, "expected a value but found '" + cur.text + "'");
        }

        void validateArgs(int fn, Node[] args) {
            int n = args.length;
            boolean ok;
            switch (fn) {
                case F_RANDOM:
                case F_SIN: case F_COS: case F_TAN: case F_ASIN: case F_ACOS: case F_ATAN:
                case F_SINH: case F_COSH: case F_TANH: case F_ABS: case F_FLOOR: case F_CEIL:
                case F_ROUND: case F_TRUNC: case F_FRAC: case F_SQRT: case F_CBRT: case F_EXP:
                case F_LOG: case F_LOG2: case F_LOG10: case F_SIGN: case F_INT: case F_I32:
                case F_SAW: case F_TRI: case F_HZ: case F_MIDI:
                    ok = n == (fn == F_RANDOM ? 0 : 1);
                    break;
                case F_ATAN2: case F_POW: case F_IMUL:
                    ok = n == 2;
                    break;
                case F_MIN: case F_MAX: case F_HYPOT:
                    ok = n >= 1;
                    break;
                case F_CLAMP: case F_MIX:
                    ok = n == 3;
                    break;
                default:
                    ok = false;
            }
            if (!ok) {
                throw err(src, cur.pos, "invalid number of arguments for "
                        + functionName(fn) + "() (received " + n + ")");
            }
        }
    }
}
