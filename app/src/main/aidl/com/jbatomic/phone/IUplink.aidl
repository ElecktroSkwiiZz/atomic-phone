package com.jbatomic.phone;
interface IUplink {
    void open(int token, int rate, int channels, boolean direct) = 0;
    int push(int token, in byte[] pcm) = 1;
    long pending(int token) = 2;
    void stop(int token) = 3;
    void destroy() = 16777114;
}
