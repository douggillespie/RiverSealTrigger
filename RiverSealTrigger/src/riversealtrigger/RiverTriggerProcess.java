package riversealtrigger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.ListIterator;

import PamController.PamController;
import PamUtils.PamCalendar;
import PamUtils.PamUtils;
import PamView.symbol.StandardSymbolManager;
import PamguardMVC.PamDataBlock;
import PamguardMVC.PamDataUnit;
import PamguardMVC.PamObservable;
import PamguardMVC.PamProcess;
import jsonStorage.JSONSQLWrapper;
import riversealtrigger.logging.RiverTriggerLogging;
import riversealtrigger.swing.RiverTriggerGraphics;
import riversealtrigger.swing.RiverTriggerSymbolManager;
import riversealtrigger.swing.TriggerDisplayProvider;
import riversealtrigger.zones.TriggerZone;
import tritechgemini.detect.DetectedRegion;
import tritechplugins.acquire.TritechAcquisition;
import tritechplugins.detect.threshold.ThresholdDetector;
import tritechplugins.detect.track.TrackChain;
import tritechplugins.detect.track.TrackLinkDataBlock;
import tritechplugins.detect.track.TrackLinkDataUnit;
import tritechplugins.detect.track.TrackLinkProcess;
import tritechplugins.detect.track.TrackVector;
import userDisplay.UserDisplayControl;

public class RiverTriggerProcess extends PamProcess {

	private RiverTriggerControl riverTriggerControl;
	private RiverTriggerDataBlock outputData;

	private HashMap<TrackLinkDataUnit, RiverTriggerDataUnit> currentTriggers = new HashMap<TrackLinkDataUnit, RiverTriggerDataUnit>();

	private Object triggerSynch = new Object();
	
	boolean isViewer;

	public RiverTriggerProcess(RiverTriggerControl riverTriggerControl) {
		super(riverTriggerControl, null);
		this.riverTriggerControl = riverTriggerControl;
		
		isViewer = riverTriggerControl.isViewer();

		outputData = new RiverTriggerDataBlock("Sonar triggers", this);
		outputData.SetLogging(new RiverTriggerLogging(outputData));
		outputData.setOverlayDraw(new RiverTriggerGraphics(riverTriggerControl));
		outputData.setPamSymbolManager(new RiverTriggerSymbolManager(outputData));
		outputData.setJSONDataSource(new JSONSQLWrapper(new RiverTriggerLogging(outputData)));

		this.addOutputDataBlock(outputData);

		UserDisplayControl.addUserDisplayProvider(new TriggerDisplayProvider(riverTriggerControl, outputData));
	}

	@Override
	public void prepareProcess() {
		super.prepareProcess();
		RiverTriggerParams params = riverTriggerControl.getTriggerParams();
		PamDataBlock source = PamController.getInstance().getDataBlockByLongName(params.dataSourceName);
		setParentDataBlock(source);

	}

	@Override
	public void newData(PamObservable o, PamDataUnit arg) {
		this.updateData(o, arg);
	}

	@Override
	public void updateData(PamObservable o, PamDataUnit arg) {
		/**
		 * Data units will come in embryonic, so can make trigger decisions while unit
		 * is still growing. 
		 */
		if (arg instanceof TrackLinkDataUnit) {
			updatedTrack((TrackLinkDataUnit) arg);
		}
	}

	private void updatedTrack(TrackLinkDataUnit track) {
		TriggerZone triggerZone = isTrigger(track); 
		if (triggerZone == null) {
			return;
		}
				
		RiverTriggerDataUnit currentTrigger = currentTriggers.get(track);
		DetectedRegion lastPt = track.getTrackChain().getLastRegion();

		double[] xy = {-lastPt.getPeakX(), lastPt.getPeakY()};
		TritechAcquisition tritechDaq = riverTriggerControl.getTritechAcquisition();
		if (tritechDaq != null) {
			xy = tritechDaq.getAbsoluteXY(lastPt);
		}
		if (currentTrigger == null) {
//			System.out.printf("Creating trigger from track UID %d at %s\n", track.getUID(), 
//					PamCalendar.formatDBDateTime(track.getTimeMilliseconds(),  true));
			// all now needs to be done on absolute coordinates. 
			currentTrigger = new RiverTriggerDataUnit(lastPt.getTimeMilliseconds(), xy[0], xy[1], track, triggerZone.getName());
			currentTriggers.put(track, currentTrigger);
			outputData.addPamData(currentTrigger);
		}
		else {
//			System.out.printf("Extending trigger with track UID %d\n", track.getUID());
			currentTrigger.setTriggerEnd(lastPt.getTimeMilliseconds(), xy[0], xy[1], track);
			outputData.updatePamData(currentTrigger, lastPt.getTimeMilliseconds());
		}
		// get rid of it if it's not going to update any more. 
		if (track.isEmbryonic() == false) {
			currentTriggers.remove(track);
		}
//		checkEndTrigger(track.getTimeMilliseconds());
//
//		if (isTrig == false) {
//			return;
//		}
//		synchronized (triggerSynch) {
//			if (currentTrigger == null) {
//				startTrigger(track);
//			}
//			else {
//				continueTrigger(track);
//			}
//		}
	}

//	private void startTrigger(TrackLinkDataUnit track) {
//		synchronized (triggerSynch) {
//			DetectedRegion lastPt = track.getTrackChain().getLastRegion();
//			currentTrigger = new RiverTriggerDataUnit(track.getEndTimeInMilliseconds(), -lastPt.getPeakX(), lastPt.getPeakY(), track);
//			currentTrigger.setTriggerEnd(lastPt.getTimeMilliseconds() + (long) riverTriggerControl.getTriggerParams().tastDuration*1000);
//			currentTrigger.setEmbryonic(true);
//			outputData.addPamData(currentTrigger);
//			
//		}
//	}
//
//	private void continueTrigger(TrackLinkDataUnit track) {
//		synchronized (triggerSynch) {
//			DetectedRegion lastPt = track.getTrackChain().getLastRegion();
//			double x = -lastPt.getPeakX();
//			double y = lastPt.getPeakY();
//			long newEnd = lastPt.getTimeMilliseconds() + (long) riverTriggerControl.getTriggerParams().tastDuration*1000;
//			currentTrigger.setTriggerEnd(newEnd, x, y, track);
//			outputData.updatePamData(currentTrigger, lastPt.getTimeMilliseconds());
//		}
//	}

//	private void checkEndTrigger(long currentMillis) {
//		synchronized (triggerSynch) {
//			if (currentTrigger == null) {
//				return;
//			}
//			if (currentMillis >= currentTrigger.getTriggerEnd()) {
//				endTrigger();
//			}
//		}
//	}
//
//	private void endTrigger() {
//		synchronized (triggerSynch) {
//			if (currentTrigger == null) {
//				return;
//			}
//			currentTrigger.setEmbryonic(false);
//			outputData.updatePamData(currentTrigger, currentTrigger.getEndTimeInMilliseconds());
//			currentTrigger = null;
//		}
//	}

	/**
	 * See if the end of the track is in one of the trigger zones. Note
	 * that if zones overlap, this is going to return the first zone that
	 * the point is in, and ignore any subsequent ones in the list. 
	 * @param track
	 * @return Trigger zone. 
	 */
	private TriggerZone getRiverZone(TrackLinkDataUnit track) {
		RiverTriggerParams trigParams = riverTriggerControl.getTriggerParams();
		ArrayList<TriggerZone> zones = trigParams.getTriggerZones();
		if (zones == null) {
			return null;
		}
		TrackChain trackChain = track.getTrackChain();
		DetectedRegion lastRegion = trackChain.getLastRegion();

//		double x = -Math.sin(lastRegion.getPeakBearing())*lastRegion.getPeakRange();
//		double y = Math.cos(lastRegion.getPeakBearing())*lastRegion.getPeakRange();
		double x = lastRegion.getPeakX();
		double y = lastRegion.getPeakY();		
		/*
		 * need to get the rotated positions, not the raw ones. This requires 
		 * a reference back to the TrackLinkProcess. 
		 */
		TritechAcquisition tritechDaq = riverTriggerControl.getTritechAcquisition();
		if (tritechDaq != null) {
			double[] absXY = tritechDaq.getAbsoluteXY(lastRegion);
			if (absXY != null) {
				x = absXY[0];
				y = absXY[1];
			}
		}
		for (TriggerZone zone : zones) {
			if (zone.contains(x, y)) {
				return zone;
			}
		}
		return null;
//		/*
//		 *  need to rotate the track according to the flow angle
//		 *  then see if the y coordinate is outside the boundaries 
//		 *  Don't need rotated X, so only bother calculating Y
//		 */
//		double angle = Math.toRadians(90-trigParams.flowDirection);
//		double sinAngle = Math.sin(angle);
//		double cosAngle = Math.cos(angle);
//		TrackChain trackChain = track.getTrackChain();
//		DetectedRegion lastRegion = trackChain.getLastRegion();
//		double x = -Math.sin(lastRegion.getPeakBearing())*lastRegion.getPeakRange();
//		double y = Math.cos(lastRegion.getPeakBearing())*lastRegion.getPeakRange();
//		double newY = y*cosAngle-x*sinAngle;
//		double[] banks = trigParams.getMidRiverRange();
//		if (newY < banks[0] ||newY >= banks[1]) {
//			return RiverTriggerParams.RIVER_BANK;
//		}
//		
//		return RiverTriggerParams.RIVER_MIDDLE;
	}
	
	/**
	 * Work out if it's a trigger, and if it is, work out which trigger zone it's in
	 * @param track
	 * @return null if no trigger, or a zone if it is a trigger. 
	 */
	private TriggerZone isTrigger(TrackLinkDataUnit track) {
		boolean complete = !track.isEmbryonic();
//		if (track.getUID() == 11000001 && complete) {
//			System.out.println("Track: " + track.getUID());
//		}
//		if (complete & track.getUID() == 276000001) {
//			System.out.println("Complete track processing");
//		}
		RiverTriggerParams trigParams = riverTriggerControl.getTriggerParams();
		
		TriggerZone riverZone = getRiverZone(track);
		if (riverZone == null) {
			return null;
		}
		RiverRegionThresholds regionThresholds = riverZone.getRiverRegionThresholds(); 
		/*
		 * IF the track is still growing, then we only continue if we're in a zone that
		 * wants immediate triggering. 
		 */
		if (track.isEmbryonic() && regionThresholds.triggerType == RiverRegionThresholds.TRIGGER_ONEND) {
			return null;
		}
		
		TrackChain trackChain = track.getTrackChain();
		// check link quality. 
		double q = trackChain.getTrackLinkScore();
//		if (track.getUID() == 440002235) {
//			System.out.printf("Score for track %d length %d is %5.3f\n", 440002235, track.getTrackChain().getRegions().size(), q);
//		}
		if (q < regionThresholds.minLinkScore) {
			return null;
		}
//		if (track.getUID() == 440002203) {
//			System.out.printf("WTF is this track here ? for track %d is %5.3f\n", 440002203, q);
//		}
		// check size
		double rSize = trackChain.getMeanRSize();
		if (rSize < regionThresholds.minRSize) {
			return null;
		}
		/*
		 * Get the absolute heading for the track in transofrmed coordinates. 
		 */
		TrackVector trackVector = track.getTrackChain().getTrackVector();
		if (trackVector == null) {
			return null;
		}
		// check heading
		double head = trackVector.getRelativeHeading(trigParams.flowDirection);
		if (Math.abs(head) < trigParams.minUpstreamDirection) {
			return null; // downstream
		}
		double len = track.getTrackChain().getEnd2EndMetres();
		if (len < regionThresholds.minLength) {
			return null;
		}

		// otherwise we're in a zone and nothing else seems wrong, so ...
		return riverZone;
	}
		
	/**
	 * Get true if the xy coordinates are downstream of the given point 
	 * based on the flow angle. 
	 * @param triggerPoint
	 * @param x
	 * @param y
	 * @return
	 */
	private boolean isDownstream(double[] triggerPoint, double x, double y) {
		/*
		 * Calculate the angle from triggerPoint to x,y, then see if 
		 * this is within 90 degrees of the flow direction. 
		 */
		double dx = x-triggerPoint[0];
		double dy = y-triggerPoint[1];
		double ang = Math.toDegrees(Math.atan2(dx, dy));
		double deltAng = ang-riverTriggerControl.getTriggerParams().flowDirection;
		deltAng = PamUtils.constrainedAngle(deltAng, 180.);
		deltAng = Math.abs(deltAng);
		
		return deltAng < 90;
	}

	@Override
	public void pamStart() {
//		currentTrigger = null;
		currentTriggers.clear();
	}

	@Override
	public void pamStop() {
//		endTrigger();
	}

	public RiverTriggerDataBlock getTriggerDataBlock() {
		return outputData;
	}

	/**
	 * @return the riverTriggerControl
	 */
	public RiverTriggerControl getRiverTriggerControl() {
		return riverTriggerControl;
	}

	/**
	 * Find the track link process that is feeding this trigger
	 * @return parent track link process. 
	 */
	public TrackLinkProcess findTrackLinkProcess() {
		/*
		 * Should simply be the parent process of the parent data block. 
		 */
		PamDataBlock parentBlock = getParentDataBlock();
		if (parentBlock == null) {
			return null;
		}
		PamProcess parentProc = parentBlock.getParentProcess();
		if (parentProc instanceof TrackLinkProcess) {
			return (TrackLinkProcess) parentProc;
		}
		else {
			return null;
		}
	}
	
	/**
	 * Find the detector (PAM Controlled Unit) feeding the trigger. 
	 * @return input detector 
	 */
	public ThresholdDetector findInputDetector() {
		TrackLinkProcess parentProcess = findTrackLinkProcess();
		if (parentProcess == null) {
			return null;
		}
		return parentProcess.getThresholdDetector();
	}

	/**
	 * Called in Viewer mode to re-link triggers to their parent tracks. 
	 */
	public void linkTriggerTracks() {
		PamDataBlock parentBlock = getParentDataBlock();
		if (parentBlock instanceof TrackLinkDataBlock == false) {
			return;
		}
		TrackLinkDataBlock trackBlock = (TrackLinkDataBlock) getParentDataBlock();
		trackBlock.sortData();
		ArrayList<TrackLinkDataUnit> tracks = trackBlock.getDataCopy();
		outputData.sortData();
		ArrayList<RiverTriggerDataUnit> trigs = outputData.getDataCopy();
		ListIterator<TrackLinkDataUnit> trackIt = tracks.listIterator();
		long oneDay = 3600000L*24L;
		for (RiverTriggerDataUnit aTrig : trigs) {
			String uidsString = aTrig.getTrackUIDList();
			try {
				String[] uids = uidsString.split(",");
				for (int i = 0; i < uids.length; i++) {
					boolean found = false;
					long uid = Long.valueOf(uids[i]);
					while (trackIt.hasNext()) {
						TrackLinkDataUnit aTrack = trackIt.next();
						if (aTrack.getUID() == uid && Math.abs(aTrack.getEndTimeInMilliseconds()-aTrig.getTimeMilliseconds()) < oneDay) {
							aTrig.getTrackDataUnits().add(aTrack);
							found = true;
							break;
						}
					}
					if (!found) {
						// need to try again from start. This could get slow. 
						trackIt = tracks.listIterator();
						while (trackIt.hasNext()) {
							TrackLinkDataUnit aTrack = trackIt.next();
							if (aTrack.getUID() == uid && Math.abs(aTrack.getEndTimeInMilliseconds()-aTrig.getTimeMilliseconds()) < oneDay) {
								aTrig.getTrackDataUnits().add(aTrack);
								found = true;
								break;
							}
						}
					}
				}
			}
			catch (Exception e) {
			}
		}
	}
}
