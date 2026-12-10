package interpreter.model.stmt;

import interpreter.exceptions.MyException;
import interpreter.model.PrgState;
import interpreter.model.exp.ValueExp;
import interpreter.model.exp.VarExp;
import interpreter.model.type.IntType;
import interpreter.model.value.IntValue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ForkStmtTest {
    private PrgState parent;
    private final IStmt body = new PrintStmt(new VarExp("v"));
    private final ForkStmt fork = new ForkStmt(body);

    @BeforeEach
    void setUp() throws MyException {
        parent = PrgState.of(new NopStmt());
        parent.getExeStack().pop();
        new VarDeclStmt("v", new IntType()).execute(parent);
        parent.getSymTable().update("v", new IntValue(10));
    }

    private PrgState forkChild() throws MyException {
        Optional<PrgState> result = fork.execute(parent);
        assertTrue(result.isPresent(), "fork must return the new thread");
        return result.get();
    }

    @Test
    void forkReturnsANewThread() throws MyException {
        PrgState child = forkChild();
        assertNotSame(parent, child);
    }

    @Test
    void theChildStackHoldsOnlyTheForkedStatement() throws MyException {
        PrgState child = forkChild();
        assertEquals(body, child.getExeStack().pop());
        assertTrue(child.getExeStack().isEmpty());
    }

    @Test
    void forkDoesNotChangeTheParentStack() throws MyException {
        forkChild();
        assertTrue(parent.getExeStack().isEmpty());       // fork itself was already popped
    }

    @Test
    void theChildStackIsADifferentObject() throws MyException {
        PrgState child = forkChild();
        assertNotSame(parent.getExeStack(), child.getExeStack());
    }

    @Test
    void theChildStartsWithTheParentsVariables() throws MyException {
        PrgState child = forkChild();
        assertEquals(new IntValue(10), child.getSymTable().lookup("v"));
    }

    @Test
    void theSymTableIsACopy() throws MyException {
        PrgState child = forkChild();
        assertNotSame(parent.getSymTable(), child.getSymTable());
    }

    @Test
    void changingTheChildsVariableDoesNotChangeTheParent() throws MyException {
        PrgState child = forkChild();
        new AssignStmt("v", new ValueExp(new IntValue(32))).execute(child);
        assertEquals(new IntValue(32), child.getSymTable().lookup("v"));
        assertEquals(new IntValue(10), parent.getSymTable().lookup("v"));
    }

    @Test
    void changingTheParentsVariableDoesNotChangeTheChild() throws MyException {
        PrgState child = forkChild();
        new AssignStmt("v", new ValueExp(new IntValue(5))).execute(parent);
        assertEquals(new IntValue(10), child.getSymTable().lookup("v"));
    }

    @Test
    void aVariableDeclaredInTheChildIsNotSeenByTheParent() throws MyException {
        PrgState child = forkChild();
        new VarDeclStmt("w", new IntType()).execute(child);
        assertTrue(child.getSymTable().isDefined("w"));
        assertFalse(parent.getSymTable().isDefined("w"));
    }

    @Test
    void theHeapOutAndFileTableAreShared() throws MyException {
        PrgState child = forkChild();
        assertSame(parent.getHeap(), child.getHeap());
        assertSame(parent.getOut(), child.getOut());
        assertSame(parent.getFileTable(), child.getFileTable());
    }

    @Test
    void aHeapWriteInTheChildIsSeenByTheParent() throws MyException {
        int address = parent.getHeap().allocate(new IntValue(22));
        PrgState child = forkChild();
        child.getHeap().update(address, new IntValue(30));
        assertEquals(new IntValue(30), parent.getHeap().get(address));
    }

    @Test
    void aPrintInTheChildAppearsInTheParentsOut() throws MyException {
        PrgState child = forkChild();
        child.oneStep();                                  // print(v)
        assertEquals(1, parent.getOut().size());
        assertEquals(new IntValue(10), parent.getOut().get(0));
    }

    @Test
    void theChildGetsANewId() throws MyException {
        PrgState child = forkChild();
        assertNotEquals(parent.getId(), child.getId());
    }

    @Test
    void twoForksGiveTwoDifferentIds() throws MyException {
        PrgState first = forkChild();
        PrgState second = forkChild();
        assertNotEquals(first.getId(), second.getId());
    }

    @Test
    void otherStatementsReturnNoNewThread() throws MyException {
        assertTrue(new NopStmt().execute(parent).isEmpty());
        assertTrue(new PrintStmt(new VarExp("v")).execute(parent).isEmpty());
    }

    @Test
    void toStringShowsTheForkedStatement() {
        assertEquals("fork(print(v))", fork.toString());
    }
}
