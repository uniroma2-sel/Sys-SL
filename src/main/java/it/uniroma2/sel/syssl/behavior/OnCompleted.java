package it.uniroma2.sel.syssl.behavior;

/**
 * Callback invoked by an {@link Action} immediately after it completes service
 * for a token — after the resource is freed and logged, but before the engine
 * picks up the next event.
 *
 * <p>This hook lets the modeller inject application logic into any Action without
 * subclassing it. Typical uses:
 * <ul>
 *   <li>Update a {@link it.uniroma2.sel.syssl.behavior.control.WhileLoop} condition based on the result of the action.</li>
 *   <li>Increment a per-token counter or accumulator.</li>
 *   <li>Write a custom application-level log entry.</li>
 * </ul>
 *
 * <p>The callback receives the token ID (to distinguish concurrent tokens) and the
 * simulation time at which the action completed.
 *
 * <p>Implemented as a {@code @FunctionalInterface} so it can be passed as a lambda:
 * <pre>
 *   Action a = obc.addAction("myAction", gen,
 *       (tokenId, time) -> loop.setCondition(tokenId, queue.size() > 0));
 * </pre>
 *
 * <p>The callback runs on the simulation thread synchronously; it must not block
 * or throw checked exceptions.
 *
 * @see Action
 * @see it.uniroma2.sel.syssl.behavior.control.WhileLoop
 */
@FunctionalInterface
public interface OnCompleted {

    /**
     * Called when the action has completed service for the given token.
     *
     * @param tokenId        the ID of the token whose service just completed
     * @param completionTime the simulation time at which service completed
     */
    void accept(String tokenId, double completionTime);
}
