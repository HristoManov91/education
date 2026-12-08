>>SOURCE FORMAT FREE
identification division.
program-id. CLAIMRULE.
data division.
working-storage section.
copy "limits.cpy".
linkage section.
01 lk-amount pic 9(4).
01 lk-decision pic x(6).
procedure division using lk-amount lk-decision.
    if lk-amount > review-limit
        move "REVIEW" to lk-decision
    else
        move "AUTO" to lk-decision
    end-if
    goback.
