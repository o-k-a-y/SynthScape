package com.synthscape.style;

/**
 * Says what's wrong with a style in words its author can act on.
 */
public class InvalidStyleException extends Exception
{
	InvalidStyleException(String message)
	{
		super(message);
	}

	InvalidStyleException(String message, Throwable cause)
	{
		super(message, cause);
	}
}
