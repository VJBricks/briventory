package controllers.forms;

import javax.validation.Constraint;
import javax.validation.Payload;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.ANNOTATION_TYPE;
import static java.lang.annotation.ElementType.TYPE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

/**
 * {@code ValidateWithAccountsRepository} is a class-level Bean Validation constraint for the forms implementing
 * {@link ValidatableWithAccountsRepository}: the {@link ValidateWithAccountsRepositoryValidator} calls their
 * {@code validate} method with the injected {@link repositories.AccountsRepository}, so that the validation can query
 * the database (for instance to check that an e-mail address is not already used).
 */
@Target({TYPE, ANNOTATION_TYPE})
@Retention(RUNTIME)
@Repeatable(ValidateWithAccountsRepository.List.class)
@Constraint(validatedBy = ValidateWithAccountsRepositoryValidator.class)
public @interface ValidateWithAccountsRepository {
  /** @return the message key used when the validation fails without reporting its own errors. */
  String message() default "error.invalid";

  /** @return the validation groups this constraint belongs to, the default group if empty. */
  Class<?>[] groups() default {};

  /** @return the payloads associated with this constraint, unused by Briventory. */
  Class<? extends Payload>[] payload() default {};

  /** Defines several {@code @ValidateWithAccountsRepository} annotations on the same element. */
  @Target({TYPE, ANNOTATION_TYPE})
  @Retention(RUNTIME)
  @interface List {
    /** @return the {@code @ValidateWithAccountsRepository} annotations defined on the element. */
    ValidateWithAccountsRepository[] value();

  }

}
