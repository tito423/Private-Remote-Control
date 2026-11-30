function makeReader(stream) {
  const iterator = stream[Symbol.asyncIterator]()
  let buffered = Buffer.alloc(0)
  return async function read(length, allowEnd = false) {
    const pieces = []
    let remaining = length
    while (remaining > 0) {
      if (buffered.length === 0) {
        const { value, done } = await iterator.next()
        if (done) {
          if (allowEnd && remaining === length) return null
          throw new Error('Incomplete desktop packet')
        }
        buffered = value
      }
      const count = Math.min(remaining, buffered.length)
      pieces.push(buffered.subarray(0, count))
      buffered = buffered.subarray(count)
      remaining -= count
    }
    return pieces.length === 1 ? pieces[0] : Buffer.concat(pieces, length)
  }
}

async function* readFrames(read, terminal) {
  let header
  while ((header = await read(4, true))) {
    const value = header.readInt32BE()
    if (terminal(value)) return
    if (value < -2 || value > 16 * 1024 * 1024) throw new Error('Invalid desktop frame')
    if (value === -1) {
      yield Buffer.concat([header, await read(16)])
    } else if (value === -2) {
      const size = await read(4)
      const length = size.readInt32BE()
      if (length < 1 || length > 64 * 1024) throw new Error('Invalid desktop control frame')
      yield Buffer.concat([header, size, await read(length)])
    } else {
      yield value === 0 ? header : Buffer.concat([header, await read(value)])
    }
  }
}

export function desktopPackets(stream) {
  return readFrames(makeReader(stream), () => false)
}
