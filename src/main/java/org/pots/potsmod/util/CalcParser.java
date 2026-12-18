package org.pots.potsmod.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import lombok.Generated;

public final class CalcParser {
   public static double ans = 0.0;
   private static final int TOK_NUM = 0;
   private static final int TOK_IDENT = 1;
   private static final int TOK_PLUS = 2;
   private static final int TOK_MINUS = 3;
   private static final int TOK_MUL = 4;
   private static final int TOK_DIV = 5;
   private static final int TOK_MOD = 6;
   private static final int TOK_POW = 7;
   private static final int TOK_LPAREN = 8;
   private static final int TOK_RPAREN = 9;
   private static final int TOK_COMMA = 10;
   private static final int TOK_EOF = 11;
   private static String src;
   private static int pos;
   private static int tokType;
   private static double tokNum;
   private static String tokIdent;

   public static Double parse(String expr) {
      Double value = preview(expr);
      if (value != null) {
         ans = value;
      }

      return value;
   }

   public static Double preview(String expr) {
      if (expr != null && !expr.isBlank()) {
         try {
            src = expr.trim();
            pos = 0;
            advance();
            double result = parseExpr();
            if (tokType != 11) {
               return null;
            } else {
               return !Double.isFinite(result) ? null : result;
            }
         } catch (Exception var3) {
            return null;
         }
      } else {
         return null;
      }
   }

   private static void advance() {
      while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) {
         pos++;
      }

      if (pos >= src.length()) {
         tokType = 11;
      } else {
         char c = src.charAt(pos);
         if (c == '+') {
            tokType = 2;
            pos++;
         } else if (c == '-') {
            tokType = 3;
            pos++;
         } else if (c == '*') {
            tokType = 4;
            pos++;
         } else if (c == '/') {
            tokType = 5;
            pos++;
         } else if (c == '%') {
            tokType = 6;
            pos++;
         } else if (c == '^') {
            tokType = 7;
            pos++;
         } else if (c == '(') {
            tokType = 8;
            pos++;
         } else if (c == ')') {
            tokType = 9;
            pos++;
         } else if (c == ',') {
            tokType = 10;
            pos++;
         } else if (Character.isDigit(c) || c == '.') {
            parseNumberToken();
         } else if (!Character.isLetter(c) && c != '_') {
            throw new RuntimeException("Unexpected character: " + c);
         } else {
            int start = pos;

            while (pos < src.length() && (Character.isLetterOrDigit(src.charAt(pos)) || src.charAt(pos) == '_')) {
               pos++;
            }

            tokIdent = src.substring(start, pos);
            tokType = 1;
         }
      }
   }

   private static void parseNumberToken() {
      int start = pos;

      while (pos < src.length() && (Character.isDigit(src.charAt(pos)) || src.charAt(pos) == '.')) {
         pos++;
      }

      if (pos < src.length() && (src.charAt(pos) == 'e' || src.charAt(pos) == 'E')) {
         int end = pos + 1;
         if (end < src.length() && (src.charAt(end) == '+' || src.charAt(end) == '-')) {
            end++;
         }

         if (end < src.length() && Character.isDigit(src.charAt(end))) {
            pos = end + 1;

            while (pos < src.length() && Character.isDigit(src.charAt(pos))) {
               pos++;
            }
         }
      }

      double value = Double.parseDouble(src.substring(start, pos));
      if (pos < src.length()) {
         int sfxStart = pos;
         int sfxEnd = pos;

         while (sfxEnd < src.length() && sfxEnd - pos < 3 && Character.isLetter(src.charAt(sfxEnd))) {
            sfxEnd++;
         }

         String sfx = src.substring(sfxStart, sfxEnd).toLowerCase(Locale.ROOT);
         if (sfx.equals("stx")) {
            value *= 262144.0;
            pos = sfxEnd;
         } else if (sfx.startsWith("le") && sfx.length() >= 2) {
            value *= 4096.0;
            pos = sfxStart + 2;
         } else if (sfx.startsWith("eb") && sfx.length() >= 2) {
            value *= 64.0;
            pos = sfxStart + 2;
         } else if (sfx.startsWith("b") && sfx.length() >= 1) {
            value *= 1.0E9;
            pos = sfxStart + 1;
         } else if (sfx.startsWith("m") && sfx.length() >= 1) {
            value *= 1000000.0;
            pos = sfxStart + 1;
         } else if (sfx.startsWith("k") && sfx.length() >= 1) {
            value *= 1000.0;
            pos = sfxStart + 1;
         }
      }

      tokNum = value;
      tokType = 0;
   }

   private static double parseExpr() {
      double left = parseTerm();

      while (tokType == 2 || tokType == 3) {
         if (tokType == 2) {
            advance();
            left += parseTerm();
         } else {
            advance();
            left -= parseTerm();
         }
      }

      return left;
   }

   private static double parseTerm() {
      double left = parseUnary();

      while (true) {
         while (tokType != 4) {
            if (tokType == 5) {
               advance();
               double r = parseUnary();
               if (r == 0.0) {
                  throw new ArithmeticException("div0");
               }

               left /= r;
            } else if (tokType == 6) {
               advance();
               double r = parseUnary();
               if (r == 0.0) {
                  throw new ArithmeticException("mod0");
               }

               left %= r;
            } else {
               if (tokType != 8 && tokType != 0 && tokType != 1) {
                  return left;
               }

               left *= parseUnary();
            }
         }

         advance();
         left *= parseUnary();
      }
   }

   private static double parsePower() {
      double base = parseAtom();
      if (tokType == 7) {
         advance();
         double exp = parseUnary();
         return Math.pow(base, exp);
      } else {
         return base;
      }
   }

   private static double parseUnary() {
      if (tokType == 3) {
         advance();
         return -parseUnary();
      } else if (tokType == 2) {
         advance();
         return parseUnary();
      } else {
         return parsePower();
      }
   }

   private static double parseAtom() {
      if (tokType == 0) {
         double v = tokNum;
         advance();
         return v;
      } else if (tokType == 8) {
         advance();
         double v = parseExpr();
         expect(9);
         return v;
      } else if (tokType == 1) {
         String name = tokIdent.toLowerCase(Locale.ROOT);
         advance();
         if (name.equals("pi")) {
            return Math.PI;
         } else if (name.equals("e")) {
            return Math.E;
         } else if (name.equals("ans")) {
            return ans;
         } else if (tokType != 8) {
            throw new RuntimeException("Unknown identifier: " + name);
         } else {
            advance();
            if (!name.equals("min") && !name.equals("max") && !name.equals("log")) {
               double a = parseExpr();
               expect(9);

               return switch (name) {
                  case "sqrt" -> {
                     if (a < 0.0) {
                        throw new ArithmeticException("sqrt<0");
                     }

                     yield Math.sqrt(a);
                  }
                  case "abs" -> Math.abs(a);
                  case "round" -> (double)Math.round(a);
                  case "floor" -> Math.floor(a);
                  case "ceil" -> Math.ceil(a);
                  case "sin" -> Math.sin(a);
                  case "cos" -> Math.cos(a);
                  case "tan" -> Math.tan(a);
                  case "ln" -> {
                     if (a <= 0.0) {
                        throw new ArithmeticException("ln<=0");
                     }

                     yield Math.log(a);
                  }
                  default -> throw new RuntimeException("Unknown function: " + name);
               };
            } else {
               double a = parseExpr();
               expect(10);
               double b = parseExpr();
               expect(9);

               return switch (name) {
                  case "min" -> Math.min(a, b);
                  case "max" -> Math.max(a, b);
                  case "log" -> Math.log(b) / Math.log(a);
                  default -> throw new RuntimeException("??");
               };
            }
         }
      } else {
         throw new RuntimeException("Unexpected token type: " + tokType);
      }
   }

   private static void expect(int type) {
      if (tokType != type) {
         throw new RuntimeException("Expected token " + type + " got " + tokType);
      } else {
         advance();
      }
   }

   public static String format(double value) {
      if (!Double.isFinite(value)) {
         return "?";
      } else {
         String raw = formatRaw(value);
         int dotIdx = raw.indexOf(46);
         String intPart = dotIdx < 0 ? raw : raw.substring(0, dotIdx);
         String decPart = dotIdx < 0 ? "" : raw.substring(dotIdx);
         boolean negative = intPart.startsWith("-");
         String digits = negative ? intPart.substring(1) : intPart;
         StringBuilder sb = new StringBuilder();
         int start = digits.length() % 3;
         if (start > 0) {
            sb.append(digits, 0, start);
         }

         for (int i = start; i < digits.length(); i += 3) {
            if (sb.length() > 0) {
               sb.append(',');
            }

            sb.append(digits, i, i + 3);
         }

         if (sb.length() == 0) {
            sb.append('0');
         }

         return (negative ? "-" : "") + sb + decPart;
      }
   }

   public static String formatRaw(double value) {
      return !Double.isFinite(value) ? "?" : BigDecimal.valueOf(value).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
   }

   @Generated
   private CalcParser() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
