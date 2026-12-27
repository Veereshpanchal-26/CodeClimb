import java.io.*;
import java.util.*;

class Solution {
    private static final BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
    private static StringTokenizer st;

    private static int nextInt() throws IOException {
        while (st == null || !st.hasMoreTokens()) {
            String line = br.readLine();
            if (line == null) throw new EOFException();
            st = new StringTokenizer(line);
        }
        return Integer.parseInt(st.nextToken());
    }

    public static void main(String[] args) throws IOException {
        int rows = nextInt();
        int cols = nextInt();
        int[][] grid = new int[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                grid[r][c] = nextInt();
            }
        }
        int top = 0;
        int bottom = rows - 1;
        int left = 0;
        int right = cols - 1;
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        while (top <= bottom && left <= right) {
            for (int c = left; c <= right; c++) {
                if (!first) sb.append(' ');
                sb.append(grid[top][c]);
                first = false;
            }
            top++;
            for (int r = top; r <= bottom; r++) {
                if (!first) sb.append(' ');
                sb.append(grid[r][right]);
                first = false;
            }
            right--;
            if (top <= bottom) {
                for (int c = right; c >= left; c--) {
                    if (!first) sb.append(' ');
                    sb.append(grid[bottom][c]);
                    first = false;
                }
                bottom--;
            }
            if (left <= right) {
                for (int r = bottom; r >= top; r--) {
                    if (!first) sb.append(' ');
                    sb.append(grid[r][left]);
                    first = false;
                }
                left++;
            }
        }
        System.out.println(sb.toString());
    }
}
