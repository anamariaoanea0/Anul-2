package util.observer;

/**
 * Observable interface implemented by subjects that notify observers of changes.
 *
 * @param <E> the type of event emitted
 */
public interface Observable<E extends Event> {

    /**
     * Registers a new observer.
     *
     * @param observer the observer to add
     */
    void addObserver(Observer<E> observer);

    /**
     * Unregisters an existing observer.
     *
     * @param observer the observer to remove
     */
    void removeObserver(Observer<E> observer);

    /**
     * Notifies all registered observers about an event.
     *
     * @param event the event to broadcast
     */
    void notifyObservers(E event);
}
