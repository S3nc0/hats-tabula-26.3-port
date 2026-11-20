/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.common.util;

import java.util.OptionalDouble;

/**
 * Evaluates the small arithmetic a number field accepts: {@code + - * /}, parentheses, unary minus and decimals
 * (e.g. {@code 2*8}, {@code -4+1.5}, {@code (3+1)/2}). Anything else, division by zero or a non-finite result is empty.
 * A comma is read as a decimal point.
 */
public final class MathExpression
{
    private final String s;
    private int pos;

    private MathExpression(String s)
    {
        this.s = s;
    }

    public static OptionalDouble eval(String text)
    {
        if(text == null)
        {
            return OptionalDouble.empty();
        }
        String t = text.replace(" ", "").replace(',', '.');
        if(t.isEmpty() || t.length() > 256)
        {
            return OptionalDouble.empty();
        }
        MathExpression p = new MathExpression(t);
        try
        {
            double v = p.sum();
            if(p.pos != t.length() || !Double.isFinite(v))
            {
                return OptionalDouble.empty();
            }
            return OptionalDouble.of(v);
        }
        catch(IllegalArgumentException e)
        {
            return OptionalDouble.empty();
        }
    }

    private double sum()
    {
        double v = product();
        while(pos < s.length())
        {
            char c = s.charAt(pos);
            if(c == '+')
            {
                pos++;
                v += product();
            }
            else if(c == '-')
            {
                pos++;
                v -= product();
            }
            else
            {
                break;
            }
        }
        return v;
    }

    private double product()
    {
        double v = unary();
        while(pos < s.length())
        {
            char c = s.charAt(pos);
            if(c == '*')
            {
                pos++;
                v *= unary();
            }
            else if(c == '/')
            {
                pos++;
                double d = unary();
                if(d == 0)
                {
                    throw new IllegalArgumentException("division by zero");
                }
                v /= d;
            }
            else
            {
                break;
            }
        }
        return v;
    }

    private double unary()
    {
        if(pos < s.length() && (s.charAt(pos) == '-' || s.charAt(pos) == '+'))
        {
            boolean neg = s.charAt(pos++) == '-';
            double v = unary();
            return neg ? -v : v;
        }
        return atom();
    }

    private double atom()
    {
        if(pos < s.length() && s.charAt(pos) == '(')
        {
            pos++;
            double v = sum();
            if(pos >= s.length() || s.charAt(pos) != ')')
            {
                throw new IllegalArgumentException("missing )");
            }
            pos++;
            return v;
        }
        int start = pos;
        boolean dot = false;
        while(pos < s.length() && (Character.isDigit(s.charAt(pos)) || (s.charAt(pos) == '.' && !dot)))
        {
            dot |= s.charAt(pos) == '.';
            pos++;
        }
        String num = s.substring(start, pos);
        if(num.isEmpty() || num.equals("."))
        {
            throw new IllegalArgumentException("number expected at " + start);
        }
        return Double.parseDouble(num);
    }
}
