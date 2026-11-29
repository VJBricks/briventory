package ch.varani.vorm.processor;

import ch.varani.vorm.Entity;

import java.io.IOException;
import java.io.Writer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.Filer;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.tools.Diagnostic;

/**
 * {@code VormProcessor} is the annotation processor of vORM. For every class annotated {@link Entity}, it checks the
 * entity against the schema of its table ({@link EntityAnalyser}) and generates its metamodel and the base of its
 * repository ({@link SourceWriter}). It also enforces that a repository creates one entity only, and, once the
 * generated sources are compiled, that every repository extends its generated base.
 */
@SupportedAnnotationTypes("ch.varani.vorm.Entity")
public final class VormProcessor extends AbstractProcessor {

  /** The entities generated, by the qualified names of their repositories. */
  private final Map<String, EntityModel> repositories = new HashMap<>();

  /** The entities whose repositories are checked once the generated sources are compiled. */
  private final List<EntityModel> generated = new ArrayList<>();

  /** Creates the processor, as javac does from its service declaration. */
  public VormProcessor() {
    super();
  }

  /** {@inheritDoc} */
  @Override
  public SourceVersion getSupportedSourceVersion() {
    return SourceVersion.latestSupported();
  }

  /** {@inheritDoc} */
  @Override
  public boolean process(final Set<? extends TypeElement> annotations, final RoundEnvironment roundEnvironment) {
    if (roundEnvironment.processingOver()) {
      generated.forEach(this::checkRepository);
      return false;
    }
    final EntityAnalyser analyser = new EntityAnalyser(processingEnv);
    final Map<TypeElement, EntityModel> models = new LinkedHashMap<>();
    for (final Element element : roundEnvironment.getElementsAnnotatedWith(Entity.class)) {
      analyser.analyse((TypeElement) element).ifPresent(model -> models.put(model.entity(), model));
    }
    models.values().stream().filter(model -> isComplete(model, models)).forEach(model -> generate(model, models));
    return true;
  }

  /**
   * Tells whether the hierarchy of an entity is valid as a whole: its root, and every child of its root. The code of
   * a hierarchy refers from the root to the children and back, so none of it is generated while one of them is
   * invalid (its errors reported).
   *
   * @param model  the model of the entity.
   * @param models the valid models of the round, by entity.
   * @return {@code true} if the code of the entity can be generated.
   */
  private static boolean isComplete(final EntityModel model, final Map<TypeElement, EntityModel> models) {
    final EntityModel root = model.isChild() ? models.get(model.parent()) : model;
    return root != null && root.children().stream().allMatch(models::containsKey);
  }

  /**
   * Generates the sources of an entity, unless another entity has already declared its repository (Invariant 1: a
   * repository creates one model).
   *
   * @param model  the model of the entity.
   * @param models the valid models of the round, by entity: the parent or the children of the entity.
   */
  private void generate(final EntityModel model, final Map<TypeElement, EntityModel> models) {
    final String repository = model.repository().getQualifiedName().toString();
    final EntityModel previous = repositories.putIfAbsent(repository, model);
    if (previous != null) {
      processingEnv.getMessager().printMessage(
          Diagnostic.Kind.ERROR, repository + " is already the repository of " + previous.entity().getQualifiedName()
                                 + ": a repository creates one entity", model.entity());
      return;
    }
    final SourceWriter writer = new SourceWriter(model, models);
    write(model.metamodel(), writer.metamodel(), model.entity());
    write(model.repositoryBase(), writer.repositoryBase(), model.entity());
    generated.add(model);
  }

  /**
   * Writes a generated source.
   *
   * @param name    the qualified name of the class.
   * @param source  its source.
   * @param origin  the entity it is generated from.
   */
  private void write(final String name, final String source, final TypeElement origin) {
    final Filer filer = processingEnv.getFiler();
    try (Writer writer = filer.createSourceFile(name, origin).openWriter()) {
      writer.write(source);
    } catch (final IOException e) {
      processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, "vORM cannot write " + name + ": "
                                                                      + e.getMessage(), origin);
    }
  }

  /**
   * Checks that the repository of an entity extends its generated base: otherwise, nothing would build the entity.
   *
   * @param model the model of the entity.
   */
  private void checkRepository(final EntityModel model) {
    final TypeElement repository = processingEnv.getElementUtils()
                                                .getTypeElement(model.repository().getQualifiedName());
    final boolean extendsBase = repository.getSuperclass().getKind() == TypeKind.DECLARED
                                && ((TypeElement) ((DeclaredType) repository.getSuperclass()).asElement())
                                       .getQualifiedName().contentEquals(model.repositoryBase());
    if (!extendsBase) {
      processingEnv.getMessager().printMessage(
          Diagnostic.Kind.ERROR, repository.getSimpleName() + " must extend the generated " + model.repositoryBase()
                                 + ": it is the repository of " + model.entity().getSimpleName(), repository);
    }
  }

}
