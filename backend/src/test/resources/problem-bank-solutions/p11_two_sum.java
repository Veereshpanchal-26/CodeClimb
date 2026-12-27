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
        long[] nums = new long[n];
        for (int i = 0; i < n; i++) {
            nums[i] = nextLong();
        }
        long target = nextLong();

        Map<Long, Integer> seen = new HashMap<>();
        for (int i = 0; i < n; i++) {
            long need = target - nums[i];
            Integer prev = seen.get(need);
            if (prev != null) {
                System.out.println(prev + " " + i);
                return;
            }
            seen.put(nums[i], i);
        }
    }
}
