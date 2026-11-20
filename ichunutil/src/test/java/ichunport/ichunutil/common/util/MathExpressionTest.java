/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.common.util;

import org.junit.jupiter.api.Test;

import java.util.OptionalDouble;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MathExpressionTest
{
    @Test
    void evaluatesTheNumberFieldExamples()
    {
        assertEquals(16, MathExpression.eval("2*8").orElseThrow(), 1e-9);
        assertEquals(-2.5, MathExpression.eval("-4+1.5").orElseThrow(), 1e-9);
        assertEquals(2, MathExpression.eval("(3+1)/2").orElseThrow(), 1e-9);
        assertEquals(7, MathExpression.eval(" 1 + 2 * 3 ").orElseThrow(), 1e-9);
        assertEquals(1.5, MathExpression.eval("1,5").orElseThrow(), 1e-9);
        assertEquals(4, MathExpression.eval("--4").orElseThrow(), 1e-9);
        assertEquals(-0.5, MathExpression.eval("-.5").orElseThrow(), 1e-9);
    }

    @Test
    void rejectsBadInput()
    {
        for(String bad : new String[] { "", "abc", "1/0", "2*", "(1+2", "1+2)", "1..2", "1e5", "NaN" })
        {
            OptionalDouble v = MathExpression.eval(bad);
            assertTrue(v.isEmpty(), "should reject '" + bad + "' but got " + v);
        }
    }
}
