package ch.varani.vorm.processor;

import java.lang.annotation.Annotation;
import java.util.Optional;

import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;

/**
 * {@code Mirrors} reads the annotations of the elements as the compiler sees them: the members of type {@code Class}
 * are read as {@link javax.lang.model.type.TypeMirror}, the classes they name being those of the compilation.
 */
final class Mirrors {

  /** No instance: the class holds functions only. */
  private Mirrors() {
  }

  /**
   * Gives the annotation of a type on an element.
   *
   * @param element    the element.
   * @param annotation the type of the annotation.
   * @return the annotation, or nothing if the element does not carry it.
   */
  static Optional<AnnotationMirror> of(final Element element, final Class<? extends Annotation> annotation) {
    return element.getAnnotationMirrors().stream()
                  .filter(mirror -> ((TypeElement) mirror.getAnnotationType().asElement()).getQualifiedName()
                                                                                         .contentEquals(
                                                                                             annotation.getName()))
                  .findFirst()
                  .map(AnnotationMirror.class::cast);
  }

  /**
   * Gives the value written for a member of an annotation.
   *
   * @param annotation the annotation.
   * @param member     the name of the member.
   * @return the value, or nothing if the member takes its default value.
   */
  static Optional<AnnotationValue> value(final AnnotationMirror annotation, final String member) {
    return annotation.getElementValues().entrySet().stream()
                     .filter(entry -> entry.getKey().getSimpleName().contentEquals(member))
                     .findFirst()
                     .map(entry -> (AnnotationValue) entry.getValue());
  }

  /**
   * Gives the class named by a required member of type {@code Class} of an annotation.
   *
   * @param annotation the annotation.
   * @param member     the name of the member, written in the source.
   * @return the type of the class, or nothing if the class does not compile (javac reports it).
   */
  static Optional<DeclaredType> classValue(final AnnotationMirror annotation, final String member) {
    return value(annotation, member).map(AnnotationValue::getValue)
                                    .filter(DeclaredType.class::isInstance)
                                    .map(DeclaredType.class::cast)
                                    .filter(type -> type.getKind() == TypeKind.DECLARED);
  }

}
