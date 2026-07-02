package it.uniroma2.sel.syssl.behavior.control;

import it.uniroma2.sel.ebpmn.bpmn.FlowNode;
import it.uniroma2.sel.ebpmn.bpmn.Participant;
import it.uniroma2.sel.ebpmn.bpmn.gateways.ParallelDivergingGateway;
import it.uniroma2.sel.ebpmn.exceptions.BPMNException;
import it.uniroma2.sel.syssl.behavior.Sequenceable;

/**
 * Sys-SL Fork: corresponds to a SysML v2 fork node.
 *
 * Extends eBPMN ParallelDivergingGateway (AND split):
 * fires one token copy on every outgoing edge simultaneously.
 *
 * Implements Sequenceable to support fluent control flow chaining.
 * Two overloads of then() are provided:
 *   - then(T target)         adds a single branch and returns the target (for chaining)
 *   - then(FlowNode... targets) adds multiple branches at once and returns this Fork
 *
 * Mapping: SysML v2 fork node -> Sys-SL Fork -> eBPMN ParallelDivergingGateway
 */
public class Fork extends ParallelDivergingGateway implements Sequenceable {

    public Fork(String name, Participant p) {
        super(name, p);
    }

    /**
     * Adds a single parallel branch and returns the target node.
     * Implements Sequenceable — allows fluent chaining on the added branch.
     *
     * @param target the branch target node
     * @return target (for fluent chaining on the branch)
     */
    @Override
    public <T extends FlowNode> T then(T target) {
        try {
            this.addOutGoingEdge(target);
        } catch (BPMNException e) {
            throw new RuntimeException("Error adding branch to Fork '"
                    + this.getName() + "' -> '" + target.getName()
                    + "': " + e.getMessage(), e);
        }
        return target;
    }

    /**
     * Adds multiple parallel branches at once and returns this Fork.
     * Useful when all branches are known upfront.
     *
     * @param targets the branch target nodes
     * @return this Fork (for further configuration if needed)
     */
    public Fork then(FlowNode... targets) {
        for (FlowNode target : targets) {
            then(target);
        }
        return this;
    }
}