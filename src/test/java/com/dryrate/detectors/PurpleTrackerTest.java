package com.dryrate.detectors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;

public class PurpleTrackerTest
{
	private final StringBuilder events = new StringBuilder();
	private PurpleTracker tracker;

	@Before
	public void setUp()
	{
		tracker = new PurpleTracker(new PurpleTracker.Listener()
		{
			@Override
			public void onCompletion()
			{
				events.append("C");
			}

			@Override
			public void onPersonalUnique()
			{
				events.append("P");
			}

			@Override
			public void onTeamUnique()
			{
				events.append("T");
			}
		});
	}

	@Test
	public void dryRun()
	{
		tracker.completion();
		tracker.chestOpened(false);
		tracker.finish();
		assertEquals("C", events.toString());
	}

	@Test
	public void personalPurpleFromChest()
	{
		tracker.completion();
		tracker.teamSignal(); // purple light/sarcophagus
		tracker.chestOpened(true);
		tracker.finish();
		assertEquals("CP", events.toString());
	}

	@Test
	public void personalPurpleFromSignalIsNotCountedTwice()
	{
		tracker.completion();
		tracker.personalSignal();
		tracker.personalSignal();
		tracker.chestOpened(true);
		tracker.finish();
		assertEquals("CP", events.toString());
	}

	@Test
	public void teammatePurpleWhenOwnChestHasNoUnique()
	{
		tracker.completion();
		tracker.teamSignal();
		tracker.chestOpened(false);
		assertEquals("CT", events.toString());
		assertTrue(tracker.isResolved());
	}

	@Test
	public void teammatePurpleWhenLeavingWithoutOpening()
	{
		tracker.completion();
		tracker.teamSignal();
		assertFalse(tracker.isResolved());
		tracker.finish();
		tracker.finish();
		assertEquals("CT", events.toString());
	}

	@Test
	public void signalsWithoutCompletionAreIgnored()
	{
		tracker.teamSignal();
		tracker.personalSignal();
		tracker.chestOpened(true);
		tracker.finish();
		assertEquals("", events.toString());
	}

	@Test
	public void newCompletionFinishesThePreviousOne()
	{
		tracker.completion();
		tracker.teamSignal();
		tracker.completion(); // never opened the first chest
		tracker.chestOpened(true);
		assertEquals("CTCP", events.toString());
	}

	@Test
	public void lateSignalsAfterChestAreIgnored()
	{
		tracker.completion();
		tracker.chestOpened(false);
		tracker.teamSignal();
		tracker.personalSignal();
		tracker.finish();
		assertEquals("C", events.toString());
	}
}
