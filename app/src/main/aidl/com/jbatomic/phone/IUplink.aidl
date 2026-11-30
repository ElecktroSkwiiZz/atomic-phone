package com.jbatomic.phone;
interface IUplink {
    void open(int token, int rate, int channels);
    int push(int token, in byte[] pcm);
    long pending(int token);
    void stop(int token);
    void destroy() = 16777114;
}
