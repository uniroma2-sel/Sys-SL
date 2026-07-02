package it.uniroma2.sel.syssl.behavior.control;

import it.uniroma2.sel.ebpmn.bpmn.FlowNode;
import it.uniroma2.sel.ebpmn.bpmn.Participant;
import it.uniroma2.sel.ebpmn.bpmn.gateways.ExclusiveConvergingGateway;
import it.uniroma2.sel.syssl.behavior.Sequenceable;

/**
 * Sys-SL Merge: corresponds to a SysML v2 merge node.
 *
 * Extends eBPMN ExclusiveConvergingGateway (XOR join): passes through
 * whichever token arrives first on any incoming edge.
 *
 * Implements {@link Sequenceable} — the default {@code then()} implementation
 * is sufficient since Merge has a single outgoing edge.
 *
 * Mapping: SysML v2 merge node -> Sys-SL Merge -> eBPMN ExclusiveConvergingGateway
 */
public class Merge extends ExclusiveConvergingGateway implements Sequenceable {

    /**
     * @param name node name
     * @param p    owning participant
     */
    public Merge(String name, Participant p) {
        super(name, p);
    }
}