package com.oooing.cinematv;

import java.math.BigInteger;

final class ProofOfWork {
    static BigInteger solve(BigInteger x,BigInteger modulus,int squares) {
        // x squared t times is x^(2^t). Android's native modular exponentiation
        // avoids allocating Java BigIntegers for every one of the 400,000 rounds.
        return x.modPow(BigInteger.ONE.shiftLeft(squares),modulus);
    }
}
