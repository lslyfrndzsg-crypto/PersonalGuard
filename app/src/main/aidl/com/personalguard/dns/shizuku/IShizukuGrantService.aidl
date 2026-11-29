package com.personalguard.dns.shizuku;

interface IShizukuGrantService {
    void destroy() = 16777114;
    int grantWriteSecureSettings(String packageName) = 1;
}
