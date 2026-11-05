package it.uniroma2.sel.syssl.behavior;

import it.uniroma2.sel.ebpmn.bpmn.Participant;
import it.uniroma2.sel.ebpmn.bpmn.tasks.Task;
import it.uniroma2.sel.ebpmn.events.TokenServiceCompleted;
import it.uniroma2.sel.ebpmn.exceptions.UnexpectedEvent;
import it.uniroma2.sel.ebpmn.generators.RandomVariableGenerator;
import it.uniroma2.sel.ebpmn.resources.Resource;

/**
 * Sys-SL Action: corresponds to a SysML v2 action usage executed by a Part.
 *
 * <p>Extends eBPMN {@link Task} and implements {@link SysAction}, providing
 * the standard service-time execution model inherited from {@code Task} and
 * the fluent {@code then()} control flow wiring inherited from {@link Sequenceable}
 * via {@code SysAction}.
 *
 * <p><b>OnCompleted hook</b>: an optional {@link OnCompleted} callback can be
 * supplied at construction time (via the 4-argument constructor or
 * {@link it.uniroma2.sel.syssl.structure.Part#addAction(String,
 * it.uniroma2.sel.ebpmn.generators.RandomVariableGenerator, OnCompleted)}).
 * The hook is invoked synchronously after the eBPMN service-completion logic
 * finishes (resource freed, log written, next token forwarded) but before the
 * engine dequeues the next event.  Because the simulation engine is
 * single-threaded, this ordering guarantee holds without any synchronisation:
 * the hook updates shared state (e.g. a
 * {@link it.uniroma2.sel.syssl.behavior.control.WhileLoop} condition) that the
 * next node will read only when the engine picks up its queued event.
 *
 * <p>Typical use — update a WhileLoop condition based on what the action "observed":
 * <pre>
 *   WhileLoop loop = sensor.whileLoop("readLoop");
 *   Action read = sensor.addAction("readSensor", gen,
 *       (tokenId, time) -> loop.setCondition(tokenId, sensorValue > threshold));
 * </pre>
 *
 * <p><b>Reliability</b>: failure and repair behaviour is fully delegated to the
 * underlying {@link it.uniroma2.sel.ebpmn.resources.Performer} resource.
 * When the Performer fails mid-service, it raises a
 * {@link it.uniroma2.sel.ebpmn.events.ResourceFailureEvent} that is handled
 * asynchronously by the event engine — Action does not need to implement any
 * failure logic itself. The token-in-service fate is governed by the
 * {@link it.uniroma2.sel.ebpmn.resources.policies.TokenOnFailure} policy
 * configured on the Performer, and queue management on repair is governed by
 * {@link it.uniroma2.sel.ebpmn.resources.policies.QueueOnFailure}.
 *
 * <p>Mapping: SysML v2 {@code action usage} → Sys-SL {@code Action} → eBPMN {@link Task}
 *
 * @author Paolo Bocciarelli
 * @version 1.0-SNAPSHOT
 * @see SysAction
 * @see Sequenceable
 * @see OnCompleted
 * @see it.uniroma2.sel.ebpmn.resources.Performer
 */
public class Action extends Task implements SysAction {

    /**
     * Optional post-service callback.  Null when no hook is needed.
     * Injected at construction time via the 4-argument constructor.
     */
    private final OnCompleted hook;

    /**
     * Constructs an Action node with no post-service callback.
     *
     * @param name           node name (matches the SysML v2 action usage name)
     * @param p              owning participant
     * @param serviceTimeGen service time distribution sampled once per token arrival
     */
    public Action(String name, Participant p, RandomVariableGenerator serviceTimeGen) {
        super(name, p, serviceTimeGen);
        this.hook = null;
    }

    /**
     * Constructs an Action node with a post-service callback.
     *
     * <p>The callback is invoked once per token, after the resource is freed and
     * the continuation token is scheduled, before the engine dequeues the next event.
     *
     * @param name           node name
     * @param p              owning participant
     * @param serviceTimeGen service time distribution
     * @param hook           callback invoked on service completion; must not be null
     */
    public Action(String name, Participant p, RandomVariableGenerator serviceTimeGen, OnCompleted hook) {
        super(name, p, serviceTimeGen);
        this.hook = hook;
    }

    /**
     * Assigns the eBPMN Resource underlying the Sys-SL Part that executes this action.
     * Delegates to {@link Task#addResource(Resource)} which registers the bidirectional
     * link between the Task and the Resource needed for failure/repair notification.
     *
     * @param r the resource to assign
     */
    @Override
    public void addResource(Resource r) {
        super.addResource(r);
    }

    /**
     * Extends Task's service-completion logic with the optional {@link OnCompleted} hook.
     *
     * <p>Execution order:
     * <ol>
     *   <li>{@code super.completeTokenService(token)} — frees the resource, writes the
     *       log, schedules the continuation {@code IncomingToken}, drains the queue.</li>
     *   <li>If a hook is set and the token was not cancelled, call
     *       {@code hook.accept(tokenId, completionTime)}.</li>
     * </ol>
     *
     * <p>The hook fires AFTER the continuation token has been placed in the engine
     * queue but BEFORE the engine dequeues it (single-threaded DES).  This is the
     * correct window for updating a {@link it.uniroma2.sel.syssl.behavior.control.WhileLoop}
     * condition: by the time the engine picks up the next event and routes it
     * through {@code LoopExit}, the condition map already holds the value set by the hook.
     *
     * <p>If the token was cancelled (resource failed mid-service), the super call
     * returns immediately without forwarding the token, so the hook must not fire
     * either — the {@code isCancelled()} guard ensures this.
     */
    @Override
    protected void completeTokenService(TokenServiceCompleted token) throws UnexpectedEvent {
        // Let Task handle resource release, logging, token forwarding, and queue drain.
        super.completeTokenService(token);

        // Fire the application hook only when service actually completed (not cancelled).
        // If cancelled, super() returned early and no token was forwarded, so the hook
        // would have no meaningful context to run in.
        if (hook != null && !token.isCancelled()) {
            hook.accept(token.getTokenId(), token.getTime());
        }
    }
}