package routing;

import java.io.*;
import java.util.*;

public class GraphFactory {
    public static Graph createGraphFromMap(String filename) throws FileNotFoundException {
        File file = new File(filename);
        if (!file.exists()) {
            throw new FileNotFoundException("The file " + filename + " does not exist.");
        }

        Map<Long, NodeImpl> nodes = new HashMap<>();
        List<EdgeImpl> edges = new ArrayList<>();

        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.split(" ");
                if (parts[0].equals("N")) {
                    long id = Long.parseLong(parts[1]);
                    double lat = Double.parseDouble(parts[2]);
                    double lon = Double.parseDouble(parts[3]);
                    nodes.put(id, new NodeImpl(id, new Coordinate(lat, lon)));
                } else if (parts[0].equals("E")) {
                    long startId = Long.parseLong(parts[1]);
                    long endId = Long.parseLong(parts[2]);
                    double length = Double.parseDouble(parts[3]);
                    String accessRights = String.join(" ", Arrays.copyOfRange(parts, 4, parts.length));

                    NodeImpl startNode = nodes.get(startId);
                    NodeImpl endNode = nodes.get(endId);

                    if (startNode != null && endNode != null) {
                        EdgeImpl toEdge = new EdgeImpl(startNode, endNode, length, accessRights);
                        EdgeImpl fromEdge = new EdgeImpl(endNode, startNode, length, invertAccessRights(accessRights));

                        startNode.addEdge(toEdge);
                        endNode.addEdge(fromEdge);

                        edges.add(toEdge);
                        edges.add(fromEdge);
                    }
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }

        return new GraphImpl(nodes, edges);
    }

    private static String invertAccessRights(String accessRights) {
        String[] rights = accessRights.split(" ");
        for (int i = 0; i < rights.length; i++) {
            rights[i] = rights[i].equals("1") ? "0" : "1";
        }
        return String.join(" ", rights);
    }

    // Node implementation
    private static class NodeImpl implements Node {
        private long id;
        private Coordinate coordinate;
        private List<Edge> edges;

        public NodeImpl(long id, Coordinate coordinate) {
            this.id = id;
            this.coordinate = coordinate;
            this.edges = new ArrayList<>();
        }

        public void addEdge(Edge edge) {
            edges.add(edge);
        }

        @Override
        public Coordinate getCoordinate() {
            return this.coordinate;
        }

        @Override
        public Edge getEdge(int idx) {
            return edges.get(idx);
        }

        @Override
        public Iterator<Edge> iterator() {
            return edges.iterator();
        }

        @Override
        public long getId() {
            return this.id;
        }

        @Override
        public void removeEdge(int idx) {
            edges.remove(idx);
        }

        @Override
        public int numEdges() {
            return edges.size();
        }
    }

    // Edge implementation
    private static class EdgeImpl implements Edge {
        private Node start;
        private Node end;
        private double length;
        private String accessRights;

        public EdgeImpl(Node start, Node end, double length, String accessRights) {
            this.start = start;
            this.end = end;
            this.length = length;
            this.accessRights = accessRights;
        }

        @Override
        public boolean allowsTravelType(TravelType tt, Direction dir) {
            String[] rights = accessRights.split(" ");
            int index = tt.ordinal() * 2 + dir.ordinal();
            return rights[index].equals("1");
        }

        @Override
        public Node getEnd() {
            return this.end;
        }

        @Override
        public double getLength() {
            return this.length;
        }

        @Override
        public Node getStart() {
            return this.start;
        }
    }

    // Graph implementation
    private static class GraphImpl implements Graph {
        private Map<Long, NodeImpl> nodes;
        private List<EdgeImpl> edges;
        private Coordinate nwCoordinate;
        private Coordinate seCoordinate;

        public GraphImpl(Map<Long, NodeImpl> nodes, List<EdgeImpl> edges) {
            this.nodes = nodes;
            this.edges = edges;
            calculateCoordinates();
        }

        private void calculateCoordinates() {
            double nwLat = Double.MIN_VALUE;
            double nwLon = Double.MAX_VALUE;
            double seLat = Double.MAX_VALUE;
            double seLon = Double.MIN_VALUE;

            for (NodeImpl node : nodes.values()) {
                Coordinate coord = node.getCoordinate();
                if (coord.getLatitude() > nwLat) {
                    nwLat = coord.getLatitude();
                }
                if (coord.getLongitude() < nwLon) {
                    nwLon = coord.getLongitude();
                }
                if (coord.getLatitude() < seLat) {
                    seLat = coord.getLatitude();
                }
                if (coord.getLongitude() > seLon) {
                    seLon = coord.getLongitude();
                }
            }

            this.nwCoordinate = new Coordinate(nwLat, nwLon);
            this.seCoordinate = new Coordinate(seLat, seLon);
        }

        @Override
        public Node getNode(long id) {
            return nodes.get(id);
        }

        @Override
        public Iterator<Node> iterator() {
            return new Iterator<Node>() {
                private Iterator<NodeImpl> iter = nodes.values().iterator();

                @Override
                public boolean hasNext() {
                    return iter.hasNext();
                }

                @Override
                public Node next() {
                    return iter.next();
                }
            };
        }

        @Override
        public int numNodes() {
            return nodes.size();
        }

        @Override
        public int numEdges() {
            return edges.size();
        }

        @Override
        public Coordinate getNWCoordinate() {
            return this.nwCoordinate;
        }

        @Override
        public Coordinate getSECoordinate() {
            return this.seCoordinate;
        }

        @Override
        public int removeIsolatedNodes() {
            int initialSize = nodes.size();
            nodes.values().removeIf(node -> node.numEdges() == 0);
            int removedNodes = initialSize - nodes.size();
            return removedNodes;
        }
        
        @Override
        public int removeUntraversableEdges(RoutingAlgorithm ra, TravelType tt) {
            int initialSize = edges.size();
            edges.removeIf(edge -> !edge.allowsTravelType(tt, Direction.FORWARD) && !edge.allowsTravelType(tt, Direction.BACKWARD));
            
            // Also remove edges from nodes
            for (NodeImpl node : nodes.values()) {
                node.edges.removeIf(edge -> !edges.contains(edge));
            }
            
            int removedEdges = initialSize - edges.size();
            return removedEdges;
        }
        

        @Override
        public boolean isOverlayGraph() {
            return false;
        }

        @Override
        public Node getNodeInUnderlyingGraph(long id) {
            return getNode(id);
        }
    }
}
