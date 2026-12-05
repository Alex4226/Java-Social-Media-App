package utils.observer;

import utils.events.Event;

/**
 * An object that wants to be notified when an {@link Observable} changes.
 *
 * @param <E> the type of events this observer receives
 */
public interface Observer<E extends Event> {

    /**
     * Called by the observable every time a change happens.
     *
     * @param event the event describing the change
     */
    void update(E event);

}
