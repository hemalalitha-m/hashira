import java.io.*;
import java.math.BigInteger;
import java.util.*;

public class SecretReconstruction {

    // Fraction class for exact rational arithmetic
    static class Fraction {
        BigInteger numerator;
        BigInteger denominator;

        Fraction(BigInteger n, BigInteger d) {
            numerator = n;
            denominator = d;
            simplify();
        }

        void simplify() {
            if (denominator.equals(BigInteger.ZERO)) return;
            BigInteger gcd = numerator.gcd(denominator);
            numerator = numerator.divide(gcd);
            denominator = denominator.divide(gcd);
            if (denominator.compareTo(BigInteger.ZERO) < 0) {
                numerator = numerator.negate();
                denominator = denominator.negate();
            }
        }

        Fraction add(Fraction other) {
            BigInteger num = numerator.multiply(other.denominator).add(other.numerator.multiply(denominator));
            BigInteger den = denominator.multiply(other.denominator);
            return new Fraction(num, den);
        }

        Fraction multiply(Fraction other) {
            return new Fraction(numerator.multiply(other.numerator), denominator.multiply(other.denominator));
        }

        Fraction divide(Fraction other) {
            return new Fraction(numerator.multiply(other.denominator), denominator.multiply(other.numerator));
        }

        BigInteger toBigInteger() {
            return numerator.divide(denominator);
        }

        boolean equalsBigInt(BigInteger val) {
            return numerator.equals(denominator.multiply(val));
        }
    }

    static class Share {
        int x;
        String value;
        int base;

        Share(int x, String value, int base) {
            this.x = x;
            this.value = value;
            this.base = base;
        }
    }

    // Convert string in any base to BigInteger
    static BigInteger baseToDecimal(String val, int base) {
        BigInteger result = BigInteger.ZERO;
        BigInteger b = BigInteger.valueOf(base);
        for (int i = 0; i < val.length(); i++) {
            char c = val.charAt(i);
            int digit = (c >= '0' && c <= '9') ? c - '0' : 10 + (c - 'a');
            result = result.multiply(b).add(BigInteger.valueOf(digit));
        }
        return result;
    }

    // Lagrange interpolation at x=0 using Fraction
    static Fraction lagrangeAtZeroFraction(List<Share> shares) {
        Fraction secret = new Fraction(BigInteger.ZERO, BigInteger.ONE);
        int k = shares.size();
        for (int i = 0; i < k; i++) {
            BigInteger xi = BigInteger.valueOf(shares.get(i).x);
            BigInteger yi = baseToDecimal(shares.get(i).value, shares.get(i).base);

            Fraction term = new Fraction(yi, BigInteger.ONE);
            for (int j = 0; j < k; j++) {
                if (i != j) {
                    BigInteger xj = BigInteger.valueOf(shares.get(j).x);
                    term = term.multiply(new Fraction(xj.negate(), xi.subtract(xj)));
                }
            }
            secret = secret.add(term);
        }
        return secret;
    }

    // Evaluate polynomial at any x using Fraction
    static Fraction evaluatePolynomialAt(List<Share> shares, int xEval) {
        Fraction result = new Fraction(BigInteger.ZERO, BigInteger.ONE);
        int k = shares.size();
        for (int i = 0; i < k; i++) {
            BigInteger xi = BigInteger.valueOf(shares.get(i).x);
            BigInteger yi = baseToDecimal(shares.get(i).value, shares.get(i).base);
            Fraction term = new Fraction(yi, BigInteger.ONE);
            for (int j = 0; j < k; j++) {
                if (i != j) {
                    BigInteger xj = BigInteger.valueOf(shares.get(j).x);
                    term = term.multiply(new Fraction(BigInteger.valueOf(xEval).subtract(xj), xi.subtract(xj)));
                }
            }
            result = result.add(term);
        }
        return result;
    }

    // Generate all combinations of k indices from n shares
    static int[][] generateCombinations(int n, int k) {
        List<int[]> list = new ArrayList<>();
        combine(n, k, 0, new int[k], list);
        return list.toArray(new int[0][]);
    }

    static void combine(int n, int k, int start, int[] comb, List<int[]> result) {
        if (k == 0) {
            result.add(comb.clone());
            return;
        }
        for (int i = start; i <= n - k; i++) {
            comb[comb.length - k] = i;
            combine(n, k - 1, i + 1, comb, result);
        }
    }

    public static void main(String[] args) {
        try {
            File file = new File("input.json"); // JSON file in same folder
            BufferedReader br = new BufferedReader(new FileReader(file));
            String line;
            int n = 0, k = 0;
            List<Share> shares = new ArrayList<>();

            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.contains("\"n\"")) {
                    n = Integer.parseInt(line.replaceAll("[^0-9]", ""));
                } else if (line.contains("\"k\"")) {
                    k = Integer.parseInt(line.replaceAll("[^0-9]", ""));
                } else if (line.contains("\"base\"")) {
                    int base = Integer.parseInt(line.replaceAll("[^0-9]", ""));
                    String valueLine = br.readLine().trim();
                    String value = valueLine.split(":")[1].replaceAll("[\",]", "").trim();
                    int x = shares.size() + 1;
                    shares.add(new Share(x, value, base));
                }
            }
            br.close();

            // Compute all k-subsets and track secret frequencies
            int[][] combinations = generateCombinations(shares.size(), k);
            Map<BigInteger, Integer> secretFreq = new HashMap<>();
            Map<BigInteger, int[]> secretCombinationMap = new HashMap<>();

            for (int[] comb : combinations) {
                List<Share> subset = new ArrayList<>();
                for (int idx : comb) subset.add(shares.get(idx));
                Fraction secFrac = lagrangeAtZeroFraction(subset);
                BigInteger sec = secFrac.toBigInteger();
                secretFreq.put(sec, secretFreq.getOrDefault(sec, 0) + 1);
                if (!secretCombinationMap.containsKey(sec)) secretCombinationMap.put(sec, comb);
            }

            // Most frequent secret
            BigInteger correctSecret = Collections.max(secretFreq.entrySet(),
                    Map.Entry.comparingByValue()).getKey();
            System.out.println("Reconstructed Secret: " + correctSecret);

            // Use any combination that produced correct secret
            int[] correctComb = secretCombinationMap.get(correctSecret);
            List<Share> correctSubset = new ArrayList<>();
            for (int idx : correctComb) correctSubset.add(shares.get(idx));

            // Detect exactly 1 wrong share
            Share wrongShare = null;
            for (Share s : shares) {
                Fraction expected = evaluatePolynomialAt(correctSubset, s.x);
                BigInteger actual = baseToDecimal(s.value, s.base);
                if (!expected.equalsBigInt(actual)) {
                    wrongShare = s; // store first mismatch
                    break; // stop at first wrong share
                }
            }

            if (wrongShare != null) {
                System.out.println("Wrong share detected: x=" + wrongShare.x + ", value=" + wrongShare.value);
            } else {
                System.out.println("No wrong shares detected.");
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
