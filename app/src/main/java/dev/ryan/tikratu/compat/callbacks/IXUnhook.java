package dev.ryan.tikratu.compat.callbacks;

public interface IXUnhook<T> {
    T getCallback();
    void unhook();
}
