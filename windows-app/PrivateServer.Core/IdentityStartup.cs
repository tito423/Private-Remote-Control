using System.Security.Cryptography;

namespace PrivateServer.Core;

public static class IdentityStartup
{
    public static T? Open<T>(Func<T> open, Func<int, bool> retry) where T : class
    {
        while (true)
        {
            try { return open(); }
            catch (CryptographicException error)
            {
                var providerError = error.GetBaseException() as CryptographicException ?? error;
                if (!retry(providerError.HResult)) return null;
            }
        }
    }
}
