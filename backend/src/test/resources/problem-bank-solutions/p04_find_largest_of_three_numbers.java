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
        long a = nextLong();
        long b = nextLong();
        long c = nextLong();
        System.out.println(Math.max(a, Math.max(b, c)));
    }
}
