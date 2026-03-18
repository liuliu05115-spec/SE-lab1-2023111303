import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Random;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Lab1App {
    private static final Pattern WORD_PATTERN = Pattern.compile("[A-Za-z]+");
    private static final double DAMPING_FACTOR = 0.85;
    private static final String RANDOM_WALK_FILE = "random_walk.txt";

    private static final Random RANDOM = new Random();
    private static final java.util.Scanner SCANNER = new java.util.Scanner(System.in, StandardCharsets.UTF_8);

    private static WordGraph graph = new WordGraph();

    public static void main(String[] args) {
        try {
            String filePath;
            if (args.length > 0) {
                filePath = args[0];
            } else {
                System.out.print("请输入文本文件路径: ");
                filePath = SCANNER.nextLine().trim();
            }

            loadGraphFromFile(filePath);
            System.out.printf("图构建完成：节点=%d, 边=%d%n", graph.nodeCount(), graph.edgeCount());

            while (true) {
                printMenu();
                String choice = SCANNER.nextLine().trim();
                switch (choice) {
                    case "1":
                        showDirectedGraph(graph);
                        break;
                    case "2":
                        System.out.print("请输入 word1: ");
                        String w1 = SCANNER.nextLine().trim();
                        System.out.print("请输入 word2: ");
                        String w2 = SCANNER.nextLine().trim();
                        System.out.println(queryBridgeWords(w1, w2));
                        break;
                    case "3":
                        System.out.print("请输入一行文本: ");
                        String inputText = SCANNER.nextLine();
                        System.out.println(generateNewText(inputText));
                        break;
                    case "4":
                        System.out.print("请输入起点单词: ");
                        String from = SCANNER.nextLine().trim();
                        System.out.print("请输入终点单词: ");
                        String to = SCANNER.nextLine().trim();
                        System.out.println(calcShortestPath(from, to));
                        break;
                    case "5":
                        System.out.print("请输入要查询 PR 的单词: ");
                        String prWord = SCANNER.nextLine().trim();
                        Double pr = calPageRank(prWord);
                        if (pr == null) {
                            System.out.printf("No \"%s\" in the graph!%n", normalizeWord(prWord));
                        } else {
                            System.out.printf("PR(\"%s\") = %.8f%n", normalizeWord(prWord), pr);
                        }
                        break;
                    case "6":
                        printTopPageRank(10);
                        break;
                    case "7":
                        System.out.print("随机游走是否启用手动中断? (y/n): ");
                        String interactive = SCANNER.nextLine().trim().toLowerCase(Locale.ROOT);
                        String walkText = "y".equals(interactive) ? randomWalkInteractive() : randomWalk();
                        System.out.println("随机游走结果:");
                        System.out.println(walkText);
                        System.out.printf("已写入文件: %s%n", RANDOM_WALK_FILE);
                        break;
                    case "0":
                        System.out.println("程序结束。");
                        return;
                    default:
                        System.out.println("无效选项，请重试。");
                }
            }
        } catch (Exception e) {
            System.err.println("程序执行失败: " + e.getMessage());
        }
    }

    private static void printMenu() {
        System.out.println();
        System.out.println("===== Lab1 功能菜单 =====");
        System.out.println("1. 展示有向图");
        System.out.println("2. 查询桥接词");
        System.out.println("3. 根据桥接词生成新文本");
        System.out.println("4. 计算两个单词最短路径");
        System.out.println("5. 计算指定单词 PageRank");
        System.out.println("6. 展示 Top10 PageRank");
        System.out.println("7. 随机游走");
        System.out.println("0. 退出");
        System.out.print("请选择: ");
    }

    private static void loadGraphFromFile(String filePath) throws IOException {
        Path path = Paths.get(filePath);
        String text = Files.readString(path, StandardCharsets.UTF_8);
        List<String> words = normalizeWords(text);

        graph = new WordGraph();
        for (String word : words) {
            graph.addNode(word);
        }
        for (int i = 0; i + 1 < words.size(); i++) {
            graph.addEdge(words.get(i), words.get(i + 1));
        }
    }

    public static void showDirectedGraph(WordGraph G) {
        if (G == null || G.nodeCount() == 0) {
            System.out.println("图为空。");
            return;
        }

        List<String> nodes = new ArrayList<>(G.getNodes());
        Collections.sort(nodes);
        for (String node : nodes) {
            Map<String, Integer> outgoing = new LinkedHashMap<>(G.getOutgoing(node));
            List<Map.Entry<String, Integer>> edges = new ArrayList<>(outgoing.entrySet());
            edges.sort(Map.Entry.comparingByKey());

            StringBuilder sb = new StringBuilder();
            sb.append(node).append(" -> ");
            if (edges.isEmpty()) {
                sb.append("(no outgoing edges)");
            } else {
                for (int i = 0; i < edges.size(); i++) {
                    if (i > 0) {
                        sb.append(", ");
                    }
                    Map.Entry<String, Integer> edge = edges.get(i);
                    sb.append(edge.getKey()).append("(").append(edge.getValue()).append(")");
                }
            }
            System.out.println(sb);
        }
    }

    public static String queryBridgeWords(String word1, String word2) {
        String w1 = normalizeWord(word1);
        String w2 = normalizeWord(word2);
        boolean hasW1 = graph.containsNode(w1);
        boolean hasW2 = graph.containsNode(w2);

        if (!hasW1 && !hasW2) {
            return String.format("No \"%s\" and \"%s\" in the graph!", w1, w2);
        }
        if (!hasW1) {
            return String.format("No \"%s\" in the graph!", w1);
        }
        if (!hasW2) {
            return String.format("No \"%s\" in the graph!", w2);
        }

        List<String> bridges = findBridgeWords(w1, w2);
        if (bridges.isEmpty()) {
            return String.format("No bridge words from \"%s\" to \"%s\"!", w1, w2);
        }
        if (bridges.size() == 1) {
            return String.format("The bridge words from \"%s\" to \"%s\" is: \"%s\".", w1, w2, bridges.get(0));
        }

        return String.format("The bridge words from \"%s\" to \"%s\" are: %s.",
                w1, w2, joinQuotedWords(bridges));
    }

    public static String generateNewText(String inputText) {
        List<String> words = normalizeWords(inputText);
        if (words.isEmpty()) {
            return "";
        }

        StringBuilder output = new StringBuilder();
        output.append(words.get(0));
        for (int i = 0; i + 1 < words.size(); i++) {
            String a = words.get(i);
            String b = words.get(i + 1);
            List<String> bridges = findBridgeWords(a, b);
            if (!bridges.isEmpty()) {
                String chosen = bridges.get(RANDOM.nextInt(bridges.size()));
                output.append(" ").append(chosen);
            }
            output.append(" ").append(b);
        }
        return output.toString();
    }

    public static String calcShortestPath(String word1, String word2) {
        String src = normalizeWord(word1);
        String dst = normalizeWord(word2);
        boolean hasSrc = graph.containsNode(src);
        boolean hasDst = graph.containsNode(dst);

        if (!hasSrc && !hasDst) {
            return String.format("No \"%s\" and \"%s\" in the graph!", src, dst);
        }
        if (!hasSrc) {
            return String.format("No \"%s\" in the graph!", src);
        }
        if (!hasDst) {
            return String.format("No \"%s\" in the graph!", dst);
        }

        Map<String, Integer> dist = new HashMap<>();
        Map<String, String> prev = new HashMap<>();
        for (String node : graph.getNodes()) {
            dist.put(node, Integer.MAX_VALUE);
        }
        dist.put(src, 0);

        PriorityQueue<NodeDistance> pq = new PriorityQueue<>(Comparator.comparingInt(n -> n.distance));
        pq.offer(new NodeDistance(src, 0));

        while (!pq.isEmpty()) {
            NodeDistance current = pq.poll();
            if (current.distance != dist.get(current.node)) {
                continue;
            }
            if (current.node.equals(dst)) {
                break;
            }

            for (Map.Entry<String, Integer> edge : graph.getOutgoing(current.node).entrySet()) {
                String next = edge.getKey();
                int weight = edge.getValue();
                int candidate = current.distance + weight;
                if (candidate < dist.get(next)) {
                    dist.put(next, candidate);
                    prev.put(next, current.node);
                    pq.offer(new NodeDistance(next, candidate));
                }
            }
        }

        if (dist.get(dst) == Integer.MAX_VALUE) {
            return String.format("No path from \"%s\" to \"%s\"!", src, dst);
        }

        List<String> path = new ArrayList<>();
        String cursor = dst;
        while (cursor != null) {
            path.add(cursor);
            cursor = prev.get(cursor);
        }
        Collections.reverse(path);
        return String.format("Shortest path from \"%s\" to \"%s\": %s (length = %d)",
                src, dst, String.join(" -> ", path), dist.get(dst));
    }

    public static Double calPageRank(String word) {
        String target = normalizeWord(word);
        if (!graph.containsNode(target)) {
            return null;
        }
        Map<String, Double> pr = computePageRank();
        return pr.get(target);
    }

    public static String randomWalk() {
        return randomWalkInternal(false);
    }

    private static String randomWalkInteractive() {
        return randomWalkInternal(true);
    }

    private static String randomWalkInternal(boolean interactive) {
        if (graph.nodeCount() == 0) {
            return "";
        }

        List<String> nodes = new ArrayList<>(graph.getNodes());
        String current = nodes.get(RANDOM.nextInt(nodes.size()));
        List<String> visitedNodes = new ArrayList<>();
        visitedNodes.add(current);

        Set<String> visitedEdges = new HashSet<>();
        while (true) {
            Map<String, Integer> outgoing = graph.getOutgoing(current);
            if (outgoing.isEmpty()) {
                break;
            }

            if (interactive) {
                System.out.print("按 Enter 继续下一步，输入 q 停止: ");
                String cmd = SCANNER.nextLine().trim().toLowerCase(Locale.ROOT);
                if ("q".equals(cmd)) {
                    break;
                }
            }

            List<String> nextCandidates = new ArrayList<>(outgoing.keySet());
            String next = nextCandidates.get(RANDOM.nextInt(nextCandidates.size()));
            String edgeKey = current + "->" + next;

            visitedNodes.add(next);
            if (visitedEdges.contains(edgeKey)) {
                break;
            }
            visitedEdges.add(edgeKey);
            current = next;
        }

        String walk = String.join(" ", visitedNodes);
        try {
            Files.writeString(Paths.get(RANDOM_WALK_FILE), walk + System.lineSeparator(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException("写入随机游走文件失败: " + e.getMessage(), e);
        }
        return walk;
    }

    private static Map<String, Double> computePageRank() {
        List<String> nodes = new ArrayList<>(graph.getNodes());
        int n = nodes.size();
        Map<String, Double> pr = new HashMap<>();
        for (String node : nodes) {
            pr.put(node, 1.0 / n);
        }

        final int maxIterations = 100;
        final double epsilon = 1e-8;
        for (int iter = 0; iter < maxIterations; iter++) {
            Map<String, Double> next = new HashMap<>();
            double base = (1.0 - DAMPING_FACTOR) / n;
            for (String node : nodes) {
                next.put(node, base);
            }

            for (String u : nodes) {
                Map<String, Integer> outgoing = graph.getOutgoing(u);
                double share = pr.get(u);
                if (outgoing.isEmpty()) {
                    double add = DAMPING_FACTOR * share / n;
                    for (String v : nodes) {
                        next.put(v, next.get(v) + add);
                    }
                } else {
                    double add = DAMPING_FACTOR * share / outgoing.size();
                    for (String v : outgoing.keySet()) {
                        next.put(v, next.get(v) + add);
                    }
                }
            }

            double delta = 0.0;
            for (String node : nodes) {
                delta += Math.abs(next.get(node) - pr.get(node));
            }
            pr = next;
            if (delta < epsilon) {
                break;
            }
        }
        return pr;
    }

    private static void printTopPageRank(int topN) {
        if (graph.nodeCount() == 0) {
            System.out.println("图为空。");
            return;
        }
        Map<String, Double> pr = computePageRank();
        List<Map.Entry<String, Double>> list = new ArrayList<>(pr.entrySet());
        list.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        int limit = Math.min(topN, list.size());
        for (int i = 0; i < limit; i++) {
            Map.Entry<String, Double> e = list.get(i);
            System.out.printf("%2d. %-20s %.8f%n", i + 1, e.getKey(), e.getValue());
        }
    }

    private static List<String> findBridgeWords(String word1, String word2) {
        String w1 = normalizeWord(word1);
        String w2 = normalizeWord(word2);
        if (!graph.containsNode(w1) || !graph.containsNode(w2)) {
            return Collections.emptyList();
        }
        List<String> bridges = new ArrayList<>();
        for (String mid : graph.getOutgoing(w1).keySet()) {
            if (graph.hasEdge(mid, w2)) {
                bridges.add(mid);
            }
        }
        Collections.sort(bridges);
        return bridges;
    }

    private static String normalizeWord(String word) {
        if (word == null) {
            return "";
        }
        Matcher matcher = WORD_PATTERN.matcher(word.toLowerCase(Locale.ROOT));
        return matcher.find() ? matcher.group() : "";
    }

    private static List<String> normalizeWords(String text) {
        List<String> result = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return result;
        }
        Matcher matcher = WORD_PATTERN.matcher(text.toLowerCase(Locale.ROOT));
        while (matcher.find()) {
            result.add(matcher.group());
        }
        return result;
    }

    private static String joinQuotedWords(List<String> words) {
        if (words.isEmpty()) {
            return "";
        }
        if (words.size() == 1) {
            return "\"" + words.get(0) + "\"";
        }
        if (words.size() == 2) {
            return "\"" + words.get(0) + "\" and \"" + words.get(1) + "\"";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < words.size(); i++) {
            if (i > 0) {
                sb.append(i == words.size() - 1 ? ", and " : ", ");
            }
            sb.append("\"").append(words.get(i)).append("\"");
        }
        return sb.toString();
    }

    public static class WordGraph {
        private final Map<String, Map<String, Integer>> adjacency = new HashMap<>();

        public void addNode(String node) {
            adjacency.computeIfAbsent(node, k -> new HashMap<>());
        }

        public void addEdge(String from, String to) {
            addNode(from);
            addNode(to);
            Map<String, Integer> outgoing = adjacency.get(from);
            outgoing.put(to, outgoing.getOrDefault(to, 0) + 1);
        }

        public boolean containsNode(String node) {
            return adjacency.containsKey(node);
        }

        public boolean hasEdge(String from, String to) {
            Map<String, Integer> outgoing = adjacency.get(from);
            return outgoing != null && outgoing.containsKey(to);
        }

        public Map<String, Integer> getOutgoing(String node) {
            return adjacency.getOrDefault(node, Collections.emptyMap());
        }

        public Set<String> getNodes() {
            return adjacency.keySet();
        }

        public int nodeCount() {
            return adjacency.size();
        }

        public int edgeCount() {
            int count = 0;
            for (Map<String, Integer> outgoing : adjacency.values()) {
                count += outgoing.size();
            }
            return count;
        }
    }

    private static class NodeDistance {
        String node;
        int distance;

        NodeDistance(String node, int distance) {
            this.node = node;
            this.distance = distance;
        }
    }
}
