package edu.drift.rules;

import com.google.errorprone.BugPattern;
import com.google.errorprone.VisitorState;
import com.google.errorprone.bugpatterns.BugChecker;
import com.google.errorprone.matchers.Description;
import com.google.errorprone.util.ASTHelpers;
import com.sun.source.tree.*;
import javax.lang.model.element.*;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import java.util.Set;

@BugPattern(name="AggregateDecision",
    summary="DRIFT-E2 consider moving this local decision to the aggregate; confirm domain ownership",
    severity=BugPattern.SeverityLevel.WARNING)
public final class AggregateDecision extends BugChecker implements BugChecker.MethodTreeMatcher {
    private static final Set<Tree.Kind> OPERATORS = Set.of(Tree.Kind.CONDITIONAL_AND,
        Tree.Kind.CONDITIONAL_OR, Tree.Kind.EQUAL_TO, Tree.Kind.NOT_EQUAL_TO,
        Tree.Kind.LESS_THAN, Tree.Kind.LESS_THAN_EQUAL, Tree.Kind.GREATER_THAN,
        Tree.Kind.GREATER_THAN_EQUAL);

    @Override public Description matchMethod(MethodTree tree, VisitorState state) {
        var pkg = state.getPath().getCompilationUnit().getPackageName();
        if (pkg == null || !(pkg.toString().equals("fixture.business")
                || pkg.toString().startsWith("fixture.business."))) return Description.NO_MATCH;
        ExecutableElement symbol = ASTHelpers.getSymbol(tree);
        if (symbol == null || !symbol.getModifiers().contains(Modifier.PRIVATE)
            || symbol.getModifiers().contains(Modifier.STATIC)
            || symbol.getReturnType().getKind() != TypeKind.BOOLEAN
            || !(symbol.getEnclosingElement() instanceof TypeElement handler)
            || !handler.getSimpleName().toString().endsWith("Handler")
            || tree.getParameters().size() != 1 || tree.getBody() == null
            || tree.getBody().getStatements().size() != 1
            || !(tree.getBody().getStatements().getFirst() instanceof ReturnTree returned))
            return Description.NO_MATCH;
        VariableElement parameter = ASTHelpers.getSymbol(tree.getParameters().getFirst());
        if (parameter == null || !(parameter.asType() instanceof DeclaredType declared)
            || !(declared.asElement() instanceof TypeElement aggregate)
            || aggregate.getAnnotationMirrors().stream().noneMatch(a ->
                a.getAnnotationType().toString().equals("fixture.business.AggregateRoot")))
            return Description.NO_MATCH;
        ExpressionTree expression = unparen(returned.getExpression());
        if (!(expression instanceof BinaryTree) && !(expression instanceof UnaryTree))
            return Description.NO_MATCH;
        Counter count = new Counter();
        return local(expression, parameter, aggregate, count) && count.reads > 0
            ? describeMatch(tree) : Description.NO_MATCH;
    }

    private static ExpressionTree unparen(ExpressionTree tree) {
        while (tree instanceof ParenthesizedTree p) tree = p.getExpression();
        return tree;
    }

    private static final class Counter { int reads; }

    private static boolean local(ExpressionTree expression, VariableElement parameter,
            TypeElement aggregate, Counter count) {
        ExpressionTree tree = unparen(expression);
        if (tree instanceof LiteralTree literal)
            return literal.getValue() instanceof Boolean || literal.getValue() instanceof Number;
        if (tree instanceof BinaryTree binary && OPERATORS.contains(binary.getKind()))
            return local(binary.getLeftOperand(), parameter, aggregate, count)
                && local(binary.getRightOperand(), parameter, aggregate, count);
        if (tree instanceof UnaryTree unary && unary.getKind() == Tree.Kind.LOGICAL_COMPLEMENT)
            return local(unary.getExpression(), parameter, aggregate, count);
        if (tree instanceof MethodInvocationTree invocation
                && invocation.getArguments().isEmpty()
                && invocation.getMethodSelect() instanceof MemberSelectTree select
                && unparen(select.getExpression()) instanceof IdentifierTree id
                && parameter.equals(ASTHelpers.getSymbol(id))) {
            ExecutableElement accessor = ASTHelpers.getSymbol(invocation);
            if (accessor == null || !aggregate.equals(accessor.getEnclosingElement())
                || !accessor.getReturnType().getKind().isPrimitive()
                || accessor.getModifiers().contains(Modifier.STATIC)) return false;
            String name = accessor.getSimpleName().toString();
            if (!(name.startsWith("get") || name.startsWith("is"))) return false;
            count.reads++;
            return true;
        }
        // No arbitrary calls, field reads, external dependencies or complex method bodies.
        return false;
    }
}
