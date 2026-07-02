package it.uniroma2.sel.syssl.behavior.control;

import it.uniroma2.sel.ebpmn.bpmn.FlowNode;
import it.uniroma2.sel.ebpmn.bpmn.Participant;
import it.uniroma2.sel.ebpmn.bpmn.gateways.ParallelConvergingGateway;
import it.uniroma2.sel.syssl.behavior.Sequenceable;

/**
 * Sys-SL Join: corresponds to a SysML v2 join node.
 *
 * Extends eBPMN ParallelConvergingGateway (AND join): waits for tokens
 * on all {@code expectedBranches} incoming edges before firing a single
 * token on the outgoing edge.
 *
 * Implements {@link Sequenceable} — the default {@code then()} implementation
 * is sufficient since Join has a single outgoing edge.
 *
 * Mapping: SysML v2 join node -> Sys-SL Join -> eBPMN ParallelConvergingGateway
 */
public class Join extends ParallelConvergingGateway implements Sequenceable {

    /**
     * @param name             node name
     * @param p                owning participant
     * @param expectedBranches number of incoming branches to wait for
     */
    public Join(String name, Participant p, int expectedBranches) {
        super(name, p, expectedBranches);
    }
}