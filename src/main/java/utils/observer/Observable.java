package utils.observer;

import utils.events.Event;

/**
 * An object that keeps a list of observers and notifies them about its changes.
 *
 * @param <E> the type of events sent to the observers
 */
public interface Observable<E extends Event> {

    /**
     * Registers an observer.
     *
     * @param o the observer to add
     * @return {@code true} if the observer was added, {@code false} if it was already registered
     */
    boolean addObserver(Observer<E> o);

    /**
     * Unregisters an observer.
     *
     * @param o the observer to remove
     * @return {@code true} if the observer was removed, {@code false} if it was not registered
     */
    boolean removeObserver(Observer<E> o);

    /**
     * Sends an event to all registered observers.
     *
     * @param event the event describing the change
     */
    void notifyObservers(E event);
}
