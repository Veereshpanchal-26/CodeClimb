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
        long[][] intervals = new long[n][2];
        for (int i = 0; i < n; i++) {
            intervals[i][0] = nextLong();
            intervals[i][1] = nextLong();
        }
        Arrays.sort(intervals, (a, b) -> {
            int cmp = Long.compare(a[0], b[0]);
            return cmp != 0 ? cmp : Long.compare(a[1], b[1]);
        });
        StringBuilder sb = new StringBuilder();
        long curStart = intervals[0][0];
        long curEnd = intervals[0][1];
        for (int i = 1; i < n; i++) {
            if (intervals[i][0] <= curEnd) {
                curEnd = Math.max(curEnd, intervals[i][1]);
            } else {
                sb.append(curStart).append(' ').append(curEnd).append('\n');
                curStart = intervals[i][0];
                curEnd = intervals[i][1];
            }
        }
        sb.append(curStart).append(' ').append(curEnd);
        System.out.println(sb.toString());
    }
}
