package edu.drift.rules;

import com.puppycrawl.tools.checkstyle.api.AbstractCheck;
import com.puppycrawl.tools.checkstyle.api.DetailAST;
import com.puppycrawl.tools.checkstyle.api.TokenTypes;

/** Narrow opt-in source convention; not a measure of comment usefulness. */
public final class ReasonCommentCheck extends AbstractCheck {
    @Override public int[] getDefaultTokens() {
        return new int[]{TokenTypes.SINGLE_LINE_COMMENT, TokenTypes.BLOCK_COMMENT_BEGIN};
    }
    @Override public int[] getAcceptableTokens() { return getDefaultTokens(); }
    @Override public int[] getRequiredTokens() { return getDefaultTokens(); }
    @Override public boolean isCommentNodesRequired() { return true; }

    @Override public void visitToken(DetailAST ast) {
        DetailAST content = ast.findFirstToken(TokenTypes.COMMENT_CONTENT);
        String text = content == null ? "" : content.getText().strip();
        if (!text.startsWith("WHY:") || text.substring(4).strip().isEmpty())
            log(ast.getLineNo(), ast.getColumnNo(), "reason.required");
    }
}
