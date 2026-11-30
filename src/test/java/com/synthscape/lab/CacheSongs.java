package com.synthscape.lab;

import com.synthscape.song.SongSource;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.GZIPInputStream;

/**
 * Reads the songs out of the game's cache on disk, which it opens read-only. The plugin asks the client
 * instead.
 */
class CacheSongs implements SongSource
{
	private static final int INDEX = 6;
	private static final int SECTOR = 520;
	private static final int GZIP = 2;

	private final Map<Integer, byte[]> songs = new TreeMap<>();
	private final Map<Integer, String> names = new HashMap<>();

	CacheSongs(Path directory, List<String> knownNames) throws IOException
	{
		Path data = directory.resolve("main_file_cache.dat2");
		byte[] index = Files.readAllBytes(directory.resolve("main_file_cache.idx" + INDEX));
		byte[] tables = Files.readAllBytes(directory.resolve("main_file_cache.idx255"));
		try (RandomAccessFile file = new RandomAccessFile(data.toFile(), "r"))
		{
			for (int archive = 0; archive < index.length / 6; archive++)
			{
				byte[] packed = read(file, index, archive);
				// The game may be writing while we read, so skip what doesn't make sense
				byte[] song = packed == null ? null : unpack(packed);
				if (song != null)
				{
					songs.put(archive, song);
				}
			}
			byte[] table = read(file, tables, INDEX);
			byte[] unpacked = table == null ? null : unpack(table);
			if (unpacked != null)
			{
				readNames(ByteBuffer.wrap(unpacked), knownNames);
			}
		}
	}

	@Override
	public byte[] load(int archiveId)
	{
		return songs.get(archiveId);
	}

	List<SongEntry> list()
	{
		List<SongEntry> list = new ArrayList<>();
		songs.keySet().forEach(id -> list.add(new SongEntry(id, names.get(id))));
		list.sort(null);
		return list;
	}

	private static byte[] read(RandomAccessFile file, byte[] index, int archive) throws IOException
	{
		int size = medium(index, archive * 6);
		int sector = medium(index, archive * 6 + 3);
		if (size == 0 || sector == 0)
		{
			return null;
		}
		byte[] out = new byte[size];
		byte[] buffer = new byte[SECTOR];
		for (int done = 0; done < size; )
		{
			if (sector == 0 || (sector + 1L) * SECTOR > file.length() + SECTOR)
			{
				return null;
			}
			int length = Math.min(512, size - done);
			file.seek((long) sector * SECTOR);
			file.readFully(buffer, 0, length + 8);
			if (((buffer[0] & 0xFF) << 8 | buffer[1] & 0xFF) != archive)
			{
				return null;
			}
			sector = medium(buffer, 4);
			System.arraycopy(buffer, 8, out, done, length);
			done += length;
		}
		return out;
	}

	private static byte[] unpack(byte[] container)
	{
		if (container.length < 9 || container[0] != GZIP)
		{
			return null;
		}
		try (GZIPInputStream in = new GZIPInputStream(
			new ByteArrayInputStream(container, 9, container.length - 9)))
		{
			return in.readNBytes(ByteBuffer.wrap(container, 5, 4).getInt());
		}
		catch (IOException e)
		{
			return null;
		}
	}

	private void readNames(ByteBuffer table, List<String> knownNames)
	{
		Map<Integer, String> byHash = new HashMap<>();
		knownNames.forEach(name -> byHash.put(name.hashCode(), name));
		int protocol = table.get();
		if (protocol >= 6)
		{
			table.getInt();
		}
		boolean named = (table.get() & 1) != 0;
		int count = number(table, protocol);
		int[] ids = new int[count];
		int id = 0;
		for (int i = 0; i < count; i++)
		{
			id += number(table, protocol);
			ids[i] = id;
		}
		for (int i = 0; named && i < count; i++)
		{
			String name = byHash.get(table.getInt());
			if (name != null)
			{
				names.put(ids[i], name);
			}
		}
	}

	private static int number(ByteBuffer table, int protocol)
	{
		return protocol >= 7 && table.get(table.position()) < 0
			? table.getInt() & Integer.MAX_VALUE
			: table.getShort() & 0xFFFF;
	}

	private static int medium(byte[] data, int at)
	{
		return (data[at] & 0xFF) << 16 | (data[at + 1] & 0xFF) << 8 | data[at + 2] & 0xFF;
	}
}
