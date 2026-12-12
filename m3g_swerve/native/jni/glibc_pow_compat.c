#include <math.h>

/*
 * Keep the Linux x86_64 bridge compatible with the project's glibc 2.17
 * baseline. On newer build hosts, the default pow symbol is GLIBC_2.29.
 */
extern double swv_glibc_pow_compat(double base, double exponent);
__asm__(".symver swv_glibc_pow_compat,pow@GLIBC_2.2.5");

double __wrap_pow(double base, double exponent)
{
    return swv_glibc_pow_compat(base, exponent);
}
