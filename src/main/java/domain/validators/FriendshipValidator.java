package domain.validators;

import domain.Friendship;

/**
 * Validator concret pentru entitatea Friendship.
 * Implementeaza interfata Validator conform sablonului de proiectare Strategy.
 */
public class FriendshipValidator implements Validator<Friendship> {

    /**
     * Creates a friendship validator. The validator has no state.
     */
    public FriendshipValidator() {
    }

    /**
     * Valideaza o relatie de prietenie intre doi utilizatori.
     *
     * @param entity entitatea de tip Friendship care se valideaza
     * @throws ValidationException daca relatia este null, daca unul dintre ID-uri este null,
     *                             sau daca un utilizator incearca sa fie prieten cu el insusi
     */
    @Override
    public void validate(Friendship entity) {
        if (entity == null) {
            throw new ValidationException("Friendship cannot be null!");
        }

        if (entity.getLeftId() == null || entity.getRightId() == null) {
            throw new ValidationException("One of the ids is invalid!");
        }

        if (entity.getLeftId().equals(entity.getRightId())) {
            throw new ValidationException("An user cannot be friends with themselves!");
        }
    }
}