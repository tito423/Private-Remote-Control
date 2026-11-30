using System.IO;
using System.Net.Http;
using NAudio.Wave;
using PrivateServer.Core;

namespace PrivateServer.App;

internal static class ViewerAudio
{
    public static async Task PlayAsync(PinnedTlsClient client, string session, CancellationToken ct)
    {
        using var response = await client.SendSignedAsync(HttpMethod.Get, $"/api/desktop/audio?session={session}",
            completion: HttpCompletionOption.ResponseHeadersRead, ct: ct).ConfigureAwait(false);
        response.EnsureSuccessStatusCode();
        await using var stream = await response.Content.ReadAsStreamAsync(ct).ConfigureAwait(false);
        var header = new byte[PcmHeader.Size];
        using (var startup = CancellationTokenSource.CreateLinkedTokenSource(ct))
        {
            startup.CancelAfter(TimeSpan.FromSeconds(10));
            await stream.ReadExactlyAsync(header, startup.Token).ConfigureAwait(false);
        }
        var format = PcmHeader.Parse(header);
        var source = new BufferedWaveProvider(new WaveFormat(format.SampleRate, 16, format.Channels))
        {
            BufferDuration = TimeSpan.FromMilliseconds(80),
            ReadFully = true,
        };
        using var output = new WaveOutEvent { DesiredLatency = 40, NumberOfBuffers = 2 };
        output.Init(source);
        using var stop = ct.Register(output.Stop);
        ct.ThrowIfCancellationRequested();
        output.Play();
        var buffer = new byte[format.SampleRate / 50 * format.BlockAlign];
        int buffered = 0;
        while (!ct.IsCancellationRequested)
        {
            int read = await stream.ReadAsync(buffer.AsMemory(buffered), ct).ConfigureAwait(false);
            if (read == 0)
            {
                if (buffered != 0) throw new InvalidDataException("Truncated PCM sample.");
                break;
            }
            buffered += read;
            int complete = buffered - buffered % format.BlockAlign;
            if (complete == 0) continue;
            if (source.BufferedBytes + complete > source.BufferLength) source.ClearBuffer();
            source.AddSamples(buffer, 0, complete);
            buffered -= complete;
            buffer.AsSpan(complete, buffered).CopyTo(buffer);
        }
    }
}
