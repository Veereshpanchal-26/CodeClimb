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
        long[] height = new long[n];
        for (int i = 0; i < n; i++) {
            height[i] = nextLong();
        }
        int left = 0;
        int right = n - 1;
        long leftMax = 0;
        long rightMax = 0;
        long water = 0;
        while (left < right) {
            if (height[left] < height[right]) {
                leftMax = Math.max(leftMax, height[left]);
                water += leftMax - height[left];
                left++;
            } else {
                rightMax = Math.max(rightMax, height[right]);
                water += rightMax - height[right];
                right--;
            }
        }
        System.out.println(water);
    }
}
