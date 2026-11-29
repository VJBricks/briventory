package ch.varani.vorm.processor;

import java.lang.annotation.Annotation;
import java.util.List;
import java.util.Optional;

import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.util.Elements;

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

  /**
   * Gives the value of a member of an annotation, the default value of the member when it is not written.
   *
   * @param elements   the utilities of the elements of the compilation.
   * @param annotation the annotation.
   * @param member     the name of the member, which the annotation type declares.
   * @return the value: a {@link String}, a {@link DeclaredType} for a class, a {@link VariableElement} for an enum
   *     constant, an {@link AnnotationMirror}, or a {@link List} of {@link AnnotationValue} for an array.
   */
  static Object member(final Elements elements, final AnnotationMirror annotation, final String member) {
    return elements.getElementValuesWithDefaults(annotation).entrySet().stream()
                   .filter(entry -> entry.getKey().getSimpleName().contentEquals(member))
                   .findFirst()
                   .orElseThrow()
                   .getValue()
                   .getValue();
  }

  /**
   * Gives the values of a member of type array of an annotation.
   *
   * @param elements   the utilities of the elements of the compilation.
   * @param annotation the annotation.
   * @param member     the name of the member.
   * @return the values, each a {@link String}, a {@link DeclaredType} or an {@link AnnotationMirror}.
   */
  static List<Object> members(final Elements elements, final AnnotationMirror annotation, final String member) {
    return ((List<?>) member(elements, annotation, member)).stream()
                                                          .map(value -> ((AnnotationValue) value).getValue())
                                                          .toList();
  }

  /**
   * Gives the strings of a member of type {@code String[]} of an annotation.
   *
   * @param elements   the utilities of the elements of the compilation.
   * @param annotation the annotation.
   * @param member     the name of the member.
   * @return the strings.
   */
  static List<String> strings(final Elements elements, final AnnotationMirror annotation, final String member) {
    return members(elements, annotation, member).stream().map(String.class::cast).toList();
  }

  /**
   * Gives the annotations of a member whose type is an array of annotations.
   *
   * @param elements   the utilities of the elements of the compilation.
   * @param annotation the annotation.
   * @param member     the name of the member.
   * @return the annotations.
   */
  static List<AnnotationMirror> annotations(final Elements elements, final AnnotationMirror annotation,
                                            final String member) {
    return members(elements, annotation, member).stream().map(AnnotationMirror.class::cast).toList();
  }

  /**
   * Gives the class named by a member of type {@code Class} of an annotation read from a compiled class (the schema
   * annotations), whose classes always resolve.
   *
   * @param value the value of the member.
   * @return the class.
   */
  static TypeElement type(final Object value) {
    return (TypeElement) ((DeclaredType) value).asElement();
  }

  /**
   * Gives the name of the enum constant of a member of an annotation.
   *
   * @param elements   the utilities of the elements of the compilation.
   * @param annotation the annotation.
   * @param member     the name of the member.
   * @return the name of the constant.
   */
  static String constant(final Elements elements, final AnnotationMirror annotation, final String member) {
    return ((VariableElement) member(elements, annotation, member)).getSimpleName().toString();
  }

}
