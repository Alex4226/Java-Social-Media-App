package utils.events;

/**
 * The kind of change that happened to an entity.
 */
public enum ChangeEventType {
    /** A new entity was added. */
    ADD,
    /** An existing entity was modified. */
    UPDATE,
    /** An entity was removed. */
    DELETE
}
