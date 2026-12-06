package com.oooing.cinematv;

import java.math.BigInteger;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class ProofOfWorkTest {
    @Test public void matchesWebsiteRepeatedSquaring() {
        for(int modulus:new int[]{17,35,101,65537})
            for(int initial:new int[]{2,5,16})
                for(int steps:new int[]{0,1,2,17,128}) {
                    BigInteger n=BigInteger.valueOf(modulus),x=BigInteger.valueOf(initial),expected=x;
                    for(int i=0;i<steps;i++)expected=expected.multiply(expected).mod(n);
                    assertEquals(expected.mod(n),ProofOfWork.solve(x,n,steps));
                }
    }
}
