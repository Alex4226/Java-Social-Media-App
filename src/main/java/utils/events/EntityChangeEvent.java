package utils.events;

/**
 * Event describing a change (add, update or delete) of an entity.
 *
 * @param <E> the type of the changed entity
 */
public class EntityChangeEvent<E> implements Event {
    private final ChangeEventType type;
    private final E data;
    private final E oldData;

    /**
     * Creates an event without a previous state, used for {@link ChangeEventType#ADD}
     * and {@link ChangeEventType#DELETE}.
     *
     * @param type the kind of change
     * @param data the added or deleted entity
     */
    public EntityChangeEvent(ChangeEventType type, E data) {
        this(type, data, null);
    }

    /**
     * Creates an event that also keeps the previous state of the entity,
     * used for {@link ChangeEventType#UPDATE}.
     *
     * @param type    the kind of change
     * @param data    the entity after the change
     * @param oldData the entity before the change
     */
    public EntityChangeEvent(ChangeEventType type, E data, E oldData) {
        this.type = type;
        this.data = data;
        this.oldData = oldData;
    }

    /**
     * Returns the kind of change.
     *
     * @return the change type
     */
    public ChangeEventType getType() {
        return this.type;
    }

    /**
     * Returns the entity after the change (or the deleted entity).
     *
     * @return the changed entity
     */
    public E getData() {
        return this.data;
    }

    /**
     * Returns the entity before the change.
     *
     * @return the previous state, or {@code null} if the event is not an update
     */
    public E getOldData() {
        return this.oldData;
    }
}
