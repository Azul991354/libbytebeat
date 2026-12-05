package libbytebeat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ExpressionParser {

    private ExpressionParser() {
    }

    public static double evaluate(
            String expression,
            long t,
            String type
    ) {
        if (expression == null) {
            throw new IllegalArgumentException(
                    "Expression cannot be null"
            );
        }

        String source = expression.trim();

        if ("Funcbeat".equals(type)) {
            source = extractFunctionBody(source);
        }

        Parser parser = new Parser(source, t);
        double result = parser.parseExpression();

        if (!parser.isAtEnd()) {
            throw new IllegalArgumentException(
                    "Unexpected token: " + parser.peek()
            );
        }

        return result;
    }

    private static String extractFunctionBody(String source) {
        String value = source.trim();

        if (!value.startsWith("function")) {
            return value;
        }

        int returnIndex = value.indexOf("return");

        if (returnIndex < 0) {
            throw new IllegalArgumentException(
                    "Funcbeat function must contain return"
            );
        }

        int semicolon = value.indexOf(";", returnIndex);

        if (semicolon < 0) {
            semicolon = value.lastIndexOf("}");
        }

        if (semicolon < returnIndex) {
            throw new IllegalArgumentException(
                    "Invalid Funcbeat function"
            );
        }

        return value.substring(
                returnIndex + 6,
                semicolon
        ).trim();
    }

    private static final class Parser {

        private final List<String> tokens =
                new ArrayList<String>();

        private final long t;

        private int position = 0;

        Parser(String source, long t) {
            this.t = t;
            tokenize(source);
        }

        boolean isAtEnd() {
            return position >= tokens.size();
        }

        String peek() {
            if (isAtEnd()) {
                return "";
            }

            return tokens.get(position);
        }

        String next() {
            if (isAtEnd()) {
                throw new IllegalArgumentException(
                        "Unexpected end of expression"
                );
            }

            return tokens.get(position++);
        }

        boolean match(String token) {
            if (peek().equals(token)) {
                position++;
                return true;
            }

            return false;
        }

        private void tokenize(String source) {
            int i = 0;

            while (i < source.length()) {
                char c = source.charAt(i);

                if (Character.isWhitespace(c)) {
                    i++;
                    continue;
                }

                if (Character.isDigit(c) || c == '.') {
                    int start = i;

                    if (c == '0'
                            && i + 1 < source.length()
                            && (source.charAt(i + 1) == 'x'
                            || source.charAt(i + 1) == 'X')) {

                        i += 2;

                        while (i < source.length()
                                && isHex(source.charAt(i))) {
                            i++;
                        }

                    } else {
                        boolean dot = false;

                        while (i < source.length()) {
                            char n = source.charAt(i);

                            if (Character.isDigit(n)) {
                                i++;
                            } else if (n == '.' && !dot) {
                                dot = true;
                                i++;
                            } else {
                                break;
                            }
                        }

                        if (i < source.length()
                                && (source.charAt(i) == 'e'
                                || source.charAt(i) == 'E')) {

                            i++;

                            if (i < source.length()
                                    && (source.charAt(i) == '+'
                                    || source.charAt(i) == '-')) {
                                i++;
                            }

                            while (i < source.length()
                                    && Character.isDigit(
                                    source.charAt(i))) {
                                i++;
                            }
                        }
                    }

                    tokens.add(source.substring(start, i));
                    continue;
                }

                if (Character.isLetter(c) || c == '_'
                        || c == '$') {

                    int start = i++;

                    while (i < source.length()) {
                        char n = source.charAt(i);

                        if (Character.isLetterOrDigit(n)
                                || n == '_'
                                || n == '$'
                                || n == '.') {
                            i++;
                        } else {
                            break;
                        }
                    }

                    tokens.add(source.substring(start, i));
                    continue;
                }

                String[] operators = {
                        ">>>", "===", "!==", "**",
                        ">>", "<<", ">=", "<=",
                        "==", "!=", "&&", "||"
                };

                boolean found = false;

                for (String operator : operators) {
                    if (source.startsWith(operator, i)) {
                        tokens.add(operator);
                        i += operator.length();
                        found = true;
                        break;
                    }
                }

                if (found) {
                    continue;
                }

                if ("+-*/%&|^~!<>()?:,".indexOf(c) >= 0) {
                    tokens.add(String.valueOf(c));
                    i++;
                    continue;
                }

                throw new IllegalArgumentException(
                        "Invalid character: " + c
                );
            }
        }

        private boolean isHex(char c) {
            return Character.digit(c, 16) >= 0;
        }

        double parseExpression() {
            return conditional();
        }

        private double conditional() {
            double condition = logicalOr();

            if (match("?")) {
                double yes = parseExpression();

                if (!match(":")) {
                    throw new IllegalArgumentException(
                            "Expected ':' in conditional expression"
                    );
                }

                double no = parseExpression();

                return condition != 0 ? yes : no;
            }

            return condition;
        }

        private double logicalOr() {
            double value = logicalAnd();

            while (match("||")) {
                double right = logicalAnd();
                value = (value != 0 || right != 0) ? 1 : 0;
            }

            return value;
        }

        private double logicalAnd() {
            double value = bitwiseOr();

            while (match("&&")) {
                double right = bitwiseOr();
                value = (value != 0 && right != 0) ? 1 : 0;
            }

            return value;
        }

        private double bitwiseOr() {
            double value = bitwiseXor();

            while (match("|")) {
                double right = bitwiseXor();
                value = toInt(value) | toInt(right);
            }

            return value;
        }

        private double bitwiseXor() {
            double value = bitwiseAnd();

            while (match("^")) {
                double right = bitwiseAnd();
                value = toInt(value) ^ toInt(right);
            }

            return value;
        }

        private double bitwiseAnd() {
            double value = equality();

            while (match("&")) {
                double right = equality();
                value = toInt(value) & toInt(right);
            }

            return value;
        }

        private double equality() {
            double value = comparison();

            while (true) {
                if (match("==") || match("===")) {
                    double right = comparison();
                    value = value == right ? 1 : 0;
                } else if (match("!=") || match("!==")) {
                    double right = comparison();
                    value = value != right ? 1 : 0;
                } else {
                    return value;
                }
            }
        }

        private double comparison() {
            double value = shift();

            while (true) {
                if (match("<")) {
                    double right = shift();
                    value = value < right ? 1 : 0;
                } else if (match(">")) {
                    double right = shift();
                    value = value > right ? 1 : 0;
                } else if (match("<=")) {
                    double right = shift();
                    value = value <= right ? 1 : 0;
                } else if (match(">=")) {
                    double right = shift();
                    value = value >= right ? 1 : 0;
                } else {
                    return value;
                }
            }
        }

        private double shift() {
            double value = additive();

            while (true) {
                if (match("<<")) {
                    double right = additive();
                    value = toInt(value) << (toInt(right) & 31);
                } else if (match(">>")) {
                    double right = additive();
                    value = toInt(value) >> (toInt(right) & 31);
                } else if (match(">>>")) {
                    double right = additive();
                    value = toInt(value) >>> (toInt(right) & 31);
                } else {
                    return value;
                }
            }
        }

        private double additive() {
            double value = multiplicative();

            while (true) {
                if (match("+")) {
                    value += multiplicative();
                } else if (match("-")) {
                    value -= multiplicative();
                } else {
                    return value;
                }
            }
        }

        private double multiplicative() {
            double value = power();

            while (true) {
                if (match("*")) {
                    value *= power();
                } else if (match("/")) {
                    value /= power();
                } else if (match("%")) {
                    value %= power();
                } else {
                    return value;
                }
            }
        }

        private double power() {
            double value = unary();

            if (match("**")) {
                value = Math.pow(value, power());
            }

            return value;
        }

        private double unary() {
            if (match("+")) {
                return unary();
            }

            if (match("-")) {
                return -unary();
            }

            if (match("!")) {
                return unary() == 0 ? 1 : 0;
            }

            if (match("~")) {
                return ~toInt(unary());
            }

            return primary();
        }

        private double primary() {
            if (match("(")) {
                double value = parseExpression();

                if (!match(")")) {
                    throw new IllegalArgumentException(
                            "Expected ')'"
                    );
                }

                return value;
            }

            String token = next();

            if (token.equals("t")) {
                return t;
            }

            if (token.equals("PI") || token.equals("Math.PI")) {
                return Math.PI;
            }

            if (token.equals("E") || token.equals("Math.E")) {
                return Math.E;
            }

            if (token.equalsIgnoreCase("true")) {
                return 1;
            }

            if (token.equalsIgnoreCase("false")
                    || token.equalsIgnoreCase("null")) {
                return 0;
            }

            if (isNumber(token)) {
                return parseNumber(token);
            }

            if (match("(")) {
                List<Double> args = new ArrayList<Double>();

                if (!match(")")) {
                    do {
                        args.add(parseExpression());
                    } while (match(","));

                    if (!match(")")) {
                        throw new IllegalArgumentException(
                                "Expected ')' after function arguments"
                        );
                    }
                }

                return callFunction(token, args);
            }

            throw new IllegalArgumentException(
                    "Unknown identifier: " + token
            );
        }

        private boolean isNumber(String value) {
            if (value.startsWith("0x")
                    || value.startsWith("0X")) {
                return true;
            }

            return Character.isDigit(value.charAt(0))
                    || value.charAt(0) == '.';
        }

        private double parseNumber(String value) {
            try {
                if (value.startsWith("0x")
                        || value.startsWith("0X")) {
                    return Long.parseLong(value.substring(2), 16);
                }

                return Double.parseDouble(value);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(
                        "Invalid number: " + value,
                        e
                );
            }
        }

        private double callFunction(
                String name,
                List<Double> args
        ) {
            String function = name;

            if (function.startsWith("Math.")) {
                function = function.substring(5);
            }

            double a = arg(args, 0);
            double b = arg(args, 1);

            switch (function) {
                case "sin":
                    return Math.sin(a);

                case "cos":
                    return Math.cos(a);

                case "tan":
                    return Math.tan(a);

                case "asin":
                    return Math.asin(a);

                case "acos":
                    return Math.acos(a);

                case "atan":
                    return Math.atan(a);

                case "atan2":
                    return Math.atan2(a, b);

                case "sqrt":
                    return Math.sqrt(a);

                case "cbrt":
                    return Math.cbrt(a);

                case "abs":
                    return Math.abs(a);

                case "floor":
                    return Math.floor(a);

                case "ceil":
                    return Math.ceil(a);

                case "round":
                    return Math.floor(a + 0.5);

                case "trunc":
                    return a < 0 ? Math.ceil(a) : Math.floor(a);

                case "sign":
                    return Math.signum(a);

                case "log":
                    return Math.log(a);

                case "log2":
                    return Math.log(a) / Math.log(2);

                case "log10":
                    return Math.log10(a);

                case "exp":
                    return Math.exp(a);

                case "pow":
                    return Math.pow(a, b);

                case "min":
                    return Math.min(a, b);

                case "max":
                    return Math.max(a, b);

                case "round":
                    return Math.round(a);

                default:
                    throw new IllegalArgumentException(
                            "Unsupported function: " + name
                    );
            }
        }

        private double arg(List<Double> args, int index) {
            if (index >= args.size()) {
                return 0;
            }

            return args.get(index);
        }

        private int toInt(double value) {
            if (Double.isNaN(value)
                    || Double.isInfinite(value)) {
                return 0;
            }

            return (int) ((long) value);
        }
    }
}
