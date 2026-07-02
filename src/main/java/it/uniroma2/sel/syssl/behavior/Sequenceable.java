package it.uniroma2.sel.syssl.behavior;

import it.uniroma2.sel.ebpmn.bpmn.FlowNode;
import it.uniroma2.sel.ebpmn.exceptions.BPMNException;

/**
 * Common contract for all Sys-SL nodes that support fluent control flow wiring.
 *
 * <p>Provides a default implementation of {@link #then(FlowNode)} that delegates
 * to {@link #addOutGoingEdge(FlowNode)}, which is already implemented by all
 * eBPMN {@link FlowNode} subclasses. This avoids repeating an identical
 * {@code then()} body in every Sys-SL node class.
 *
 * <p>Implemented by all Sys-SL behavioral and control nodes:
 * <ul>
 *   <li>Action nodes: {@link SysAction} extends this interface, so
 *       {@code Action}, {@code SendAction}, and {@code AcceptAction}
 *       inherit {@code then()} automatically.</li>
 *   <li>Control nodes: {@code Merge} and {@code Join} use the default
 *       implementation directly; {@code Decide} and {@code Fork} override
 *       it with node-specific semantics.</li>
 * </ul>
 *
 * @see SysAction
 * @see FlowNode
 */
public interface Sequenceable {

    /**
     * Adds an outgoing control flow edge from this node to {@code target}.
     * Declared here as an abstract contract — all implementing classes inherit
     * this method from their eBPMN {@link FlowNode} base class and do not need
     * to provide an explicit implementation.
     *
     * @param target the next node in the control flow
     * @throws BPMNException if the edge cannot be added (e.g. duplicate edge)
     */
    void addOutGoingEdge(FlowNode target) throws BPMNException;

    /**
     * Wires a control flow edge from this node to {@code target} and returns
     * {@code target} for fluent chaining.
     *
     * <p>The generic return type {@code T} preserves the concrete type of the
     * target node, allowing subsequent calls in the chain to access
     * type-specific methods without casting. For example:
     * <pre>
     *   satellite.start()
     *       .then(mergeNode)
     *       .then(collectData)
     *       .then(decide)
     *           .when(0.8, compressData)
     *               .then(transmitData);
     * </pre>
     *
     * @param <T>    the concrete type of the target node
     * @param target the next node in the control flow
     * @return {@code target} (for fluent chaining)
     * @throws RuntimeException wrapping any {@link BPMNException} raised by
     *                          {@link #addOutGoingEdge(FlowNode)}
     */
    default <T extends FlowNode> T then(T target) {
        try {
            addOutGoingEdge(target);
        } catch (BPMNException e) {
            throw new RuntimeException(e);
        }
        return target;
    }
}