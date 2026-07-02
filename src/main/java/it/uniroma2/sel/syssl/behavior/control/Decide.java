package it.uniroma2.sel.syssl.behavior.control;

import it.uniroma2.sel.ebpmn.bpmn.FlowNode;
import it.uniroma2.sel.ebpmn.bpmn.Participant;
import it.uniroma2.sel.ebpmn.bpmn.gateways.ExclusiveDivergingGateway;
import it.uniroma2.sel.ebpmn.exceptions.BPMNException;
import it.uniroma2.sel.syssl.behavior.Sequenceable;

/**
 * Sys-SL Decide: corresponds to a SysML v2 decide node.
 *
 * Extends eBPMN ExclusiveDivergingGateway (XOR split): routes the incoming
 * token to exactly one outgoing branch based on routing probabilities.
 *
 * Three methods are provided for control flow wiring:
 * <ul>
 *   <li>{@link #when(double, FlowNode)} — adds a branch with an explicit probability.</li>
 *   <li>{@link #otherwise(FlowNode)} — adds the residual branch whose probability
 *       is automatically computed as {@code 1.0 - sum(previous probabilities)}.</li>
 *   <li>{@link #then(FlowNode)} — override of {@link Sequenceable#then}: delegates
 *       to {@code when(1.0, target)}, i.e. a single deterministic outgoing branch.
 *       Use of {@code then()} on a Decide node is discouraged — prefer {@code when()}
 *       and {@code otherwise()} to make routing probabilities explicit.</li>
 * </ul>
 *
 * Mapping: SysML v2 decide node -> Sys-SL Decide -> eBPMN ExclusiveDivergingGateway
 */
public class Decide extends ExclusiveDivergingGateway implements Sequenceable {

    /** Cumulative sum of routing probabilities added so far. Used by otherwise(). */
    private double sumProb = 0.0;

    public Decide(String name, Participant p) {
        super(name, p);
    }

    /**
     * Adds an outgoing branch with the specified routing probability.
     * Returns the target node for fluent chaining on that branch.
     *
     * @param probability routing probability for this branch (0.0 to 1.0)
     * @param target      the branch target node
     * @return target (for fluent chaining on the branch)
     */
    public <T extends FlowNode> T when(double probability, T target) {
        try {
            this.addOutGoingEdge(target, probability);
            sumProb += probability;
        } catch (BPMNException e) {
            throw new RuntimeException("Error adding branch to Decide '"
                    + this.getName() + "': " + e.getMessage(), e);
        }
        return target;
    }

    /**
     * Adds the residual outgoing branch whose probability is automatically
     * computed as {@code 1.0 - sum(previously added probabilities)}.
     * Should be called last, after all {@code when()} branches have been added.
     *
     * @param target the residual branch target node
     * @return target (for fluent chaining on the branch)
     */
    public <T extends FlowNode> T otherwise(T target) {
        return when(1.0 - sumProb, target);
    }

    /**
     * Implements {@link Sequenceable#then}: delegates to {@code when(1.0, target)}.
     * Provided for API uniformity but discouraged on Decide nodes — use
     * {@link #when(double, FlowNode)} and {@link #otherwise(FlowNode)} instead
     * to keep routing probabilities explicit.
     *
     * @param target the single outgoing target node
     * @return target (for fluent chaining)
     */
    @Override
    public <T extends FlowNode> T then(T target) {
        return when(1.0, target);
    }
}