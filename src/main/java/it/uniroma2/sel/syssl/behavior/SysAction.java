package it.uniroma2.sel.syssl.behavior;

import it.uniroma2.sel.ebpmn.resources.Resource;

/**
 * Common contract for all Sys-SL behavioral action nodes.
 *
 * <p>Extends {@link Sequenceable} to inherit the fluent {@code then()} API
 * for control flow wiring, and adds {@link #addResource(Resource)} for
 * resource assignment.
 *
 * <p>Implemented by the three Sys-SL action node types:
 * <ul>
 *   <li>{@link Action} — a standard behavioral action executed by a Part.</li>
 *   <li>{@link SendAction} — a send action that transmits a message to another system.</li>
 *   <li>{@link AcceptAction} — an accept action that receives a message from another system.</li>
 * </ul>
 *
 * <p>Control nodes ({@code Decide}, {@code Merge}, {@code Fork}, {@code Join})
 * implement {@link Sequenceable} directly but do NOT implement {@code SysAction}
 * — they have no resource and no service time.
 *
 * <p>Mapping: SysML v2 action usage -> Sys-SL SysAction implementor -> eBPMN Task subclass
 *
 * @see Sequenceable
 * @see Action
 * @see SendAction
 * @see AcceptAction
 */
public interface SysAction extends Sequenceable {

    /**
     * Assigns a resource (Part) to this action.
     * The action will only execute when the resource is available,
     * and will be affected by resource failures according to the
     * configured {@link it.uniroma2.sel.ebpmn.resources.policies.TokenOnFailure} policy.
     *
     * @param r the eBPMN Resource underlying the Sys-SL Part that executes this action
     */
    void addResource(Resource r);
}