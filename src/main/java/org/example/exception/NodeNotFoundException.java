package org.example.exception;

/** Thrown when a requested node id is not in the dataset. Mapped to HTTP 404. */
public class NodeNotFoundException extends RuntimeException {

    public NodeNotFoundException(String nodeId) {
        super("Graph node " + nodeId + " does not exist");
    }
}
