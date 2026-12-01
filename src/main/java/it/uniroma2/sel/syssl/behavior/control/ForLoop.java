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
 * Sys-SL ForLoop: repeats a body of actions exactly {@code n} times.
 *
 * Wraps two internal eBPMN nodes registered with the owning Participant:
 *   - a Merge (entry)  — XOR convergence point, visited on every iteration
 *   - a LoopExit (exit) — counter-based gateway: routes the token back to
 *                         entry for iterations 1…(n-1), then forwards it to
 *                         the post-loop node on iteration n.
 *
 * Multiple concurrent tokens are fully supported: each token has its own
 * iteration counter, keyed by tokenId, inside LoopExit.
 *
 * Typical wiring:
 * <pre>
 *   ForLoop loop = obc.forLoop("name", 5);  // via Part factory
 *
 *   satellite.start()
 *       .then(loop.entry())   // enter the loop (Merge)
 *       .then(action1)
 *       .then(action2)
 *       .then(action3)
 *       .then(loop.exit());   // back-edge / counter check (LoopExit)
 *
 *   loop.then(satellite.end()); // post-loop continuation
 * </pre>
 *
 * Mapping: SysML v2 loop node usage → Sys-SL ForLoop → eBPMN Merge + custom FlowNode
 */
public class ForLoop {

    private final Merge    entryNode;
    private final LoopExit exitNode;

    /**
     * @param name  base name — internal nodes get suffixes "_entry" and "_exit"
     * @param p     owning participant
     * @param n     number of iterations (must be ≥ 1)
     */
    public ForLoop(String name, Participant p, int n) {
        if (n < 1)
            throw new IllegalArgumentException("ForLoop iterations must be >= 1, got: " + n);
        this.entryNode = new Merge(name + "_entry", p);
        this.exitNode  = new LoopExit(name + "_exit", p, n, entryNode);
    }

    /**
     * Returns the loop entry node (a Merge).
     * Wire the preceding node to this:  prevNode.then(loop.entry())
     */
    public Merge entry() {
        return entryNode;
    }

    /**
     * Returns the loop exit node (the counter gateway).
     * Wire the last body action to this:  lastAction.then(loop.exit())
     */
    public LoopExit exit() {
        return exitNode;
    }

    /**
     * Sets the post-loop continuation node (reached after all n iterations).
     * Must be called before the simulation starts.
     *
     * @param target the node to execute after the loop completes
     * @return target (for fluent chaining)
     */
    public <T extends FlowNode> T then(T target) {
        exitNode.setExitTarget(target);
        return target;
    }

    // =========================================================================
    // LoopExit — counter-based routing gateway
    // =========================================================================

    /**
     * Internal counter-based gateway.
     *
     * On each incoming token:
     *   - increments that token's iteration counter
     *   - if count < n: routes back to entryNode (next iteration)
     *   - if count == n: removes the counter entry and routes to exitTarget
     */
    public static class LoopExit extends FlowNode {

        private final int      nRep;
        private final FlowNode loopBackNode;
        private       FlowNode exitTarget;

        private final Map<String, Integer> counts = new HashMap<>();

        LoopExit(String name, Participant p, int n, FlowNode loopBackNode) {
            super(name, p);
            this.nRep            = n;
            this.loopBackNode = loopBackNode;

        }

        /** Called by ForLoop.then() to set the post-loop destination. */
        public void setExitTarget(FlowNode target) {
            this.exitTarget = target;
        }

        @Override
        public void handleEvent(IncomingToken t) throws UnexpectedEvent {

            int count = counts.merge(t.getTokenId(), 1, Integer::sum);

            System.out.println(t.getTime() + ") " + getParticipant().getName()
                    + " - " + getName()
                    + ": token " + t.getTokenId()
                    + " — iteration " + count + "/" + nRep);

            final FlowNode target;
            if (count < nRep) {
                target = loopBackNode;
            } else {
                counts.remove(t.getTokenId());
                if (exitTarget == null)
                    throw new IllegalStateException(
                        "ForLoop '" + getName() + "': exit target not set. "
                        + "Call loop.then(nextNode) before running the simulation.");
                target = exitTarget;
            }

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
            throw new UnexpectedEvent("LoopExit '" + getName()
                    + "' received unexpected event: " + e.getClass().getSimpleName());
        }
    }
}
