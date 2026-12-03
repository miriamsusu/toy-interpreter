package interpreter.model.stmt;

import interpreter.exceptions.MyException;
import interpreter.model.PrgState;
import interpreter.model.exp.IExp;
import interpreter.model.value.IValue;

import java.util.Optional;

public record PrintStmt(IExp exp) implements IStmt {
    @Override
    public Optional<PrgState> execute(PrgState prgState) throws MyException {
        IValue val=exp.eval(prgState.getSymTable(), prgState.getHeap());
        prgState.getOut().add(val);
        return Optional.empty();
    }

    @Override
    public String toString() {
        return "print(" + exp + ")";
    }
}
