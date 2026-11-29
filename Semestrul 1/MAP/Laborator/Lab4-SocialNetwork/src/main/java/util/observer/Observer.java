package util.observer;

/**
 * Observer interface implemented by components that react to data changes.
 *
 * @param <E> the type of event observed
 */
public interface Observer<E extends Event> {

    /**
     * Called when an observed subject notifies its observers of a change.
     *
     * @param event the event describing the change
     */
    void update(E event);
}
