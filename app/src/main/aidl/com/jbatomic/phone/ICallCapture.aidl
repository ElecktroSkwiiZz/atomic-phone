package com.jbatomic.phone;
interface ICallCapture {
    int open(int token) = 0;
    byte[] pull(int token) = 1;
    void stop(int token) = 2;
    void destroy() = 16777114;
}
