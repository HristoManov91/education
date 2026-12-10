package edu.drift.rules;

import com.google.errorprone.BugPattern;
import com.google.errorprone.VisitorState;
import com.google.errorprone.bugpatterns.BugChecker;
import com.google.errorprone.matchers.Description;
import com.google.errorprone.util.ASTHelpers;
import com.sun.source.tree.MethodInvocationTree;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;

@BugPattern(name="InjectedTime", summary="DRIFT-E1 use an approved injected Clock in business code",
    severity=BugPattern.SeverityLevel.ERROR)
public final class InjectedTime extends BugChecker implements BugChecker.MethodInvocationTreeMatcher {
    @Override public Description matchMethodInvocation(MethodInvocationTree tree, VisitorState state) {
        var pkg = state.getPath().getCompilationUnit().getPackageName();
        if (pkg == null || !(pkg.toString().equals("fixture.business")
                || pkg.toString().startsWith("fixture.business."))) return Description.NO_MATCH;
        ExecutableElement method = ASTHelpers.getSymbol(tree);
        if (method == null || !(method.getEnclosingElement() instanceof TypeElement owner))
            return Description.NO_MATCH;
        String type = owner.getQualifiedName().toString();
        String name = method.getSimpleName().toString();
        boolean bad = switch (type) {
            case "java.time.Instant", "java.time.LocalDate" ->
                name.equals("now") && method.getParameters().isEmpty();
            case "java.lang.System" -> name.equals("currentTimeMillis");
            case "java.time.Clock" -> name.equals("system") || name.equals("systemUTC")
                || name.equals("systemDefaultZone");
            default -> false;
        };
        return bad ? describeMatch(tree) : Description.NO_MATCH;
    }
}
