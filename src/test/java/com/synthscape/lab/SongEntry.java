package com.synthscape.lab;

class SongEntry implements Comparable<SongEntry>
{
	final int id;
	private final String name;

	SongEntry(int id, String name)
	{
		this.id = id;
		this.name = name;
	}

	// Named songs first
	@Override
	public int compareTo(SongEntry other)
	{
		if ((name == null) != (other.name == null))
		{
			return name == null ? 1 : -1;
		}
		return name == null ? Integer.compare(id, other.id) : name.compareTo(other.name);
	}

	@Override
	public String toString()
	{
		return name == null ? "Song " + id : Character.toUpperCase(name.charAt(0)) + name.substring(1) + "  (" + id + ")";
	}
}
