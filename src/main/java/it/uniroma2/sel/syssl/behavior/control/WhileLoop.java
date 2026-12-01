package it.uniroma2.sel.syssl.behavior.control;

import java.util.HashMap;
import java.util.Map;

import it.uniroma2.sel.ebpmn.bpmn.FlowNode;
import it.uniroma2.sel.ebpmn.bpmn.Participant;
import it.uniroma2.sel.ebpmn.events.Event;
import it.uniroma2.sel.ebpmn.events.IncomingMessage;
import it.uniroma2.sel.ebpmn.events.IncomingToken;
import it.uniroma2.sel.ebpmn.events.StartProcess;
import it.uniroma2.sel.ebpmn.events.TokenServiceCompleted;
import it.uniroma2.sel.ebpmn.exceptions.UnexpectedEvent;

/**
 * Sys-SL WhileLoop: repeats a body of actions as long as a boolean condition
 * evaluates to {@code true}.
 *
 * <p>Like {@link ForLoop}, this node wraps two internal eBPMN nodes:
 * <ul>
 *   <li>A {@link Merge} (entry) — XOR convergence point, visited on every
 *       iteration.  The token arrives here both on first entry and on loop-back.</li>
 *   <li>A {@link LoopExit} (exit) — condition-based gateway.  On each token
 *       arrival it reads a per-token boolean from an internal map and routes:
 *       {@code true} → back to entry (next iteration),
 *       {@code false} → forward to the post-loop node.</li>
 * </ul>
 *
 * <p><b>How to set the condition</b>: the condition map is updated by calling
 * {@link #setCondition(String, boolean)} or, more conveniently, by passing an
 * {@link it.uniroma2.sel.syssl.behavior.OnCompleted} hook to the last (or any)
 * action inside the loop body.  The hook runs synchronously after the action
 * completes — after the token is forwarded but before the engine dequeues the
 * next event — so {@code LoopExit} always sees the condition already set:
 *
 * <pre>
 *   WhileLoop loop = sensor.whileLoop("readLoop");
 *
 *   Action executeCommand = actuator.addAction("executeCommand", gen);
 *   Action readSensor     = sensor.addAction("readSensor", gen,
 *       (tokenId, time) -> loop.setCondition(tokenId, sensorValue > threshold));
 *
 *   satellite.start()
 *       .then(loop.entry())       // enter the loop
 *       .then(executeCommand)
 *       .then(readSensor)
 *       .then(loop.exit());       // check condition, route back or exit
 *
 *   loop.then(satellite.end());   // post-loop continuation
 * </pre>
 *
 * <p><b>Default condition (first iteration)</b>: before any hook fires, the
 * default is {@code true} (continue).  This gives do-while semantics: the body
 * always runs at least once.  Pass {@code false} as {@code defaultContinue} for
 * while semantics (exit immediately if the condition was never set).
 *
 * <p><b>Concurrent tokens</b>: each token has its own condition entry keyed by
 * {@code tokenId}, so multiple tokens can traverse the loop simultaneously and
 * independently.
 *
 * <p>Mapping: SysML v2 loop node usage with Boolean condition →
 *             Sys-SL WhileLoop → eBPMN Merge + custom FlowNode
 *
 * @see it.uniroma2.sel.syssl.behavior.OnCompleted
 * @see ForLoop
 */
public class WhileLoop {

    private final Merge    entryNode;
    private final LoopExit exitNode;

    /**
     * Constructs a WhileLoop with do-while semantics (default condition = {@code true}).
     *
     * @param name base name — internal nodes get suffixes "_entry" and "_exit"
     * @param p    owning participant
     */
    public WhileLoop(String name, Participant p) {
        this(name, p, true);
    }

    /**
     * Constructs a WhileLoop with explicit default condition.
     *
     * @param name             base name — internal nodes get suffixes "_entry" and "_exit"
     * @param p                owning participant
     * @param defaultContinue  condition used for a token that has never called
     *                         {@link #setCondition(String, boolean)};
     *                         {@code true} = do-while (body runs at least once),
     *                         {@code false} = while (may exit on first check)
     */
    public WhileLoop(String name, Participant p, boolean defaultContinue) {
        this.entryNode = new Merge(name + "_entry", p);
        this.exitNode  = new LoopExit(name + "_exit", p, defaultContinue, entryNode);
    }

    /**
     * Returns the loop entry node (a Merge).
     * Wire the preceding node to this:  {@code prevNode.then(loop.entry())}.
     */
    public Merge entry() {
        return entryNode;
    }

    /**
     * Returns the loop exit node (the condition gateway).
     * Wire the last body action to this:  {@code lastAction.then(loop.exit())}.
     */
    public LoopExit exit() {
        return exitNode;
    }

    /**
     * Sets the post-loop continuation node (reached when the condition is {@code false}).
     * Must be called before the simulation starts.
     *
     * @param target the node to execute after the loop terminates
     * @return target (for fluent chaining)
     */
    public <T extends FlowNode> T then(T target) {
        exitNode.setExitTarget(target);
        return target;
    }

    /**
     * Updates the loop condition for the given token.
     *
     * <p>Typically called inside an {@link it.uniroma2.sel.syssl.behavior.OnCompleted}
     * hook on one of the loop body's actions:
     * <pre>
     *   (tokenId, time) -> loop.setCondition(tokenId, sensorValue &gt; threshold)
     * </pre>
     *
     * @param tokenId       the token whose routing is being decided
     * @param continueLoop  {@code true} to iterate again, {@code false} to exit
     */
    public void setCondition(String tokenId, boolean continueLoop) {
        exitNode.setCondition(tokenId, continueLoop);
    }

    // =========================================================================
    // LoopExit — condition-based routing gateway
    // =========================================================================

    /**
     * Internal condition-based gateway.
     *
     * <p>On each incoming token:
     * <ol>
     *   <li>Reads the boolean condition from the per-token map (default if absent).</li>
     *   <li>If {@code true}: routes back to {@code entryNode} (next iteration).</li>
     *   <li>If {@code false}: removes the map entry and routes to {@code exitTarget}.</li>
     * </ol>
     */
    public static class LoopExit extends FlowNode {

        // The condition applied to a token that has never called setCondition().
        // true  → do-while: body always executes at least once.
        // false → while:    exit immediately if no condition was set.
        private final boolean defaultContinue;

        // Node to jump back to when the condition is true (the Merge entry).
        private final FlowNode loopBackNode;

        // Node to proceed to when the condition is false.  Set by WhileLoop.then().
        private FlowNode exitTarget;

        // Per-token condition state.  Keyed by tokenId to support concurrent tokens.
        // Entries are removed on loop exit to avoid stale state accumulation.
        private final Map<String, Boolean> conditions = new HashMap<>();

        LoopExit(String name, Participant p, boolean defaultContinue, FlowNode loopBackNode) {
            super(name, p);
            this.defaultContinue = defaultContinue;
            this.loopBackNode    = loopBackNode;
        }

        /**
         * Updates the continue/exit decision for the specified token.
         * Called externally — typically from an {@link it.uniroma2.sel.syssl.behavior.OnCompleted}
         * hook on a body action.
         *
         * @param tokenId       the token being routed
         * @param continueLoop  {@code true} → next iteration, {@code false} → exit
         */
        public void setCondition(String tokenId, boolean continueLoop) {
            conditions.put(tokenId, continueLoop);
        }

        /** Called by {@link WhileLoop#then(FlowNode)} to set the post-loop destination. */
        public void setExitTarget(FlowNode target) {
            this.exitTarget = target;
        }

        @Override
        public void handleEvent(IncomingToken t) throws UnexpectedEvent {

            // Read the condition for this token; fall back to the default if not yet set.
            // The condition is typically set by an OnCompleted hook on the last body action,
            // which fires synchronously before the engine dequeues this event.
            boolean continueLoop = conditions.getOrDefault(t.getTokenId(), defaultContinue);

            System.out.println(t.getTime() + ") " + getParticipant().getName()
                    + " - " + getName()
                    + ": token " + t.getTokenId()
                    + " — continueLoop=" + continueLoop);

            final FlowNode target;
            if (continueLoop) {
                // Condition is true: loop back for another iteration.
                // Keep the condition entry in the map; the hook will overwrite it next time.
                target = loopBackNode;
            } else {
                // Condition is false: exit the loop.
                // Remove the condition entry to avoid stale state for future tokens with the same ID.
                conditions.remove(t.getTokenId());
                if (exitTarget == null)
                    throw new IllegalStateException(
                            "WhileLoop '" + getName() + "': exit target not set. "
                            + "Call loop.then(nextNode) before running the simulation.");
                target = exitTarget;
            }

            // Forward the token to the chosen target using the same eBPMN routing pattern
            // used by ExclusiveDivergingGateway: create a new IncomingToken and schedule it.
            IncomingToken next = new IncomingToken(
                    t.getTokenId(), t.getTime(), target, t.getStartTimestamp());
            target.receiveEvent(next);
        }

        @Override
        public void handleEvent(IncomingMessage m) throws UnexpectedEvent {
            unexpectedEvent(m);
        }

        @Override
        public void handleEvent(TokenServiceCompleted s) throws UnexpectedEvent {
            unexpectedEvent(s);
        }

        @Override
        public void handleEvent(StartProcess s) throws UnexpectedEvent {
            unexpectedEvent(s);
        }

        @Override
        protected void unexpectedEvent(Event e) throws UnexpectedEvent {
            throw new UnexpectedEvent("WhileLoop.LoopExit '" + getName()
                    + "' received unexpected event: " + e.getClass().getSimpleName());
        }
    }
}
