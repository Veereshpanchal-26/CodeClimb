import java.io.*;

class Solution {
    public static void main(String[] args) throws IOException {
        BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
        String s = br.readLine();
        String t = br.readLine();
        if (s == null) s = "";
        if (t == null) t = "";
        int m = s.length();
        int n = t.length();
        int[] dp = new int[n + 1];
        for (int j = 0; j <= n; j++) {
            dp[j] = j;
        }
        for (int i = 1; i <= m; i++) {
            int[] next = new int[n + 1];
            next[0] = i;
            char sc = s.charAt(i - 1);
            for (int j = 1; j <= n; j++) {
                if (sc == t.charAt(j - 1)) {
                    next[j] = dp[j - 1];
                } else {
                    next[j] = 1 + Math.min(dp[j], Math.min(next[j - 1], dp[j - 1]));
                }
            }
            dp = next;
        }
        System.out.println(dp[n]);
    }
}
