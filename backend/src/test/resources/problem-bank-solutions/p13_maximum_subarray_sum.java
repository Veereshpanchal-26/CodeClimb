import java.io.*;
import java.util.*;

class Solution {
    private static final BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
    private static StringTokenizer st;

    private static long nextLong() throws IOException {
        while (st == null || !st.hasMoreTokens()) {
            String line = br.readLine();
            if (line == null) throw new EOFException();
            st = new StringTokenizer(line);
        }
        return Long.parseLong(st.nextToken());
    }

    public static void main(String[] args) throws IOException {
        int n = (int) nextLong();
        long current = nextLong();
        long best = current;
        for (int i = 1; i < n; i++) {
            long val = nextLong();
            current = Math.max(val, current + val);
            best = Math.max(best, current);
        }
        System.out.println(best);
    }
}
