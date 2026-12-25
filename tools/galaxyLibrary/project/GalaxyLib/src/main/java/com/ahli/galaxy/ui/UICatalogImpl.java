// This is an open source non-commercial project. Dear PVS-Studio, please check it.
// PVS-Studio Static Code Analyzer for C, C++ and C#: http://www.viva64.com

package com.ahli.galaxy.ui;

import com.ahli.galaxy.game.GameDef;
import com.ahli.galaxy.parser.DeduplicationIntensity;
import com.ahli.galaxy.parser.UICatalogParser;
import com.ahli.galaxy.parser.XmlParserAalto;
import com.ahli.galaxy.parser.interfaces.ParsedXmlConsumer;
import com.ahli.galaxy.parser.interfaces.XmlParser;
import com.ahli.galaxy.ui.exceptions.UIException;
import com.ahli.galaxy.ui.interfaces.UICatalog;
import com.ahli.galaxy.ui.interfaces.UIConstant;
import com.ahli.galaxy.ui.interfaces.UIElement;
import com.ahli.galaxy.ui.interfaces.UIFrame;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.collections.impl.map.mutable.UnifiedMap;
import org.eclipse.collections.impl.map.strategy.mutable.UnifiedMapWithHashingStrategy;
import org.jspecify.annotations.NonNull;
import org.xml.sax.SAXException;

import javax.xml.parsers.ParserConfigurationException;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/***
 * Represents a container for UI frame.**
 *
 * @author Ahli
 */
@Slf4j
public class UICatalogImpl implements UICatalog {
	
	private static final String UNDERSCORE = "_";
	private final List<UITemplate> templates;
	private final List<UITemplate> blizzOnlyTemplates;
	private final Map<String, UIConstant> constants;
	private final Map<String, UIConstant> blizzOnlyConstants;
	private final Map<String, UIFrame> handles;
	private transient Map<String, List<UITemplate>> templatesByFile;
	private transient Map<String, List<UITemplate>> blizzOnlyTemplatesByFile;
	private List<String> blizzOnlyLayouts;
	private ParsedXmlConsumer parser;
	//	@Override
	// internal, used during processing
	@Getter
	private String curBasePath;
	
	public UICatalogImpl() {
		templates = new ArrayList<>(2500);
		blizzOnlyTemplates = new ArrayList<>();
		constants = new UnifiedMapWithHashingStrategy<>(CaseInsensitiveStringHashingStrategy.INSTANCE, 800);
		blizzOnlyConstants = new UnifiedMapWithHashingStrategy<>(CaseInsensitiveStringHashingStrategy.INSTANCE, 0);
		blizzOnlyLayouts = new ArrayList<>(25);
		handles = new UnifiedMap<>(650);
		templatesByFile = new UnifiedMapWithHashingStrategy<>(CaseInsensitiveStringHashingStrategy.INSTANCE, 320);
		blizzOnlyTemplatesByFile =
				new UnifiedMapWithHashingStrategy<>(CaseInsensitiveStringHashingStrategy.INSTANCE, 0);
	}
	
	public UICatalogImpl(final GameDef gameDef) {
		if (gameDef != null) {
			if ("sc2".equals(gameDef.nameHandle())) {
				templates = new ArrayList<>(2365);
				blizzOnlyTemplates = new ArrayList<>(17);
				constants = new UnifiedMapWithHashingStrategy<>(CaseInsensitiveStringHashingStrategy.INSTANCE, 1241);
				blizzOnlyConstants =
						new UnifiedMapWithHashingStrategy<>(CaseInsensitiveStringHashingStrategy.INSTANCE, 0);
				blizzOnlyLayouts = new ArrayList<>(14);
				handles = new UnifiedMap<>(242);
				templatesByFile =
						new UnifiedMapWithHashingStrategy<>(CaseInsensitiveStringHashingStrategy.INSTANCE, 320);
				blizzOnlyTemplatesByFile =
						new UnifiedMapWithHashingStrategy<>(CaseInsensitiveStringHashingStrategy.INSTANCE, 17);
				return;
			} else if ("heroes".equals(gameDef.nameHandle())) {
				templates = new ArrayList<>(2093);
				blizzOnlyTemplates = new ArrayList<>(6);
				constants = new UnifiedMapWithHashingStrategy<>(CaseInsensitiveStringHashingStrategy.INSTANCE, 449);
				blizzOnlyConstants =
						new UnifiedMapWithHashingStrategy<>(CaseInsensitiveStringHashingStrategy.INSTANCE, 0);
				blizzOnlyLayouts = new ArrayList<>(11);
				handles = new UnifiedMap<>(367);
				templatesByFile =
						new UnifiedMapWithHashingStrategy<>(CaseInsensitiveStringHashingStrategy.INSTANCE, 280);
				blizzOnlyTemplatesByFile =
						new UnifiedMapWithHashingStrategy<>(CaseInsensitiveStringHashingStrategy.INSTANCE, 6);
				return;
			}
		}
		templates = new ArrayList<>(2500);
		blizzOnlyTemplates = new ArrayList<>();
		constants = new UnifiedMapWithHashingStrategy<>(CaseInsensitiveStringHashingStrategy.INSTANCE, 800);
		blizzOnlyConstants = new UnifiedMapWithHashingStrategy<>(CaseInsensitiveStringHashingStrategy.INSTANCE, 0);
		blizzOnlyLayouts = new ArrayList<>(16);
		handles = new UnifiedMap<>(650);
		templatesByFile = new UnifiedMapWithHashingStrategy<>(CaseInsensitiveStringHashingStrategy.INSTANCE, 320);
		blizzOnlyTemplatesByFile =
				new UnifiedMapWithHashingStrategy<>(CaseInsensitiveStringHashingStrategy.INSTANCE, 0);
	}
	
	/**
	 * Constructor.
	 *
	 * @throws ParserConfigurationException
	 */
	public UICatalogImpl(
			final int templatesCapacity,
			final int blizzOnlyTemplatesCapacity,
			final int constantsCapacity,
			final int blizzOnlyConstantsCapacity,
			final int blizzOnlyLayoutsCapacity,
			final int handlesCapacity) {
		templates = new ArrayList<>(templatesCapacity);
		blizzOnlyTemplates = new ArrayList<>(blizzOnlyTemplatesCapacity);
		constants =
				new UnifiedMapWithHashingStrategy<>(CaseInsensitiveStringHashingStrategy.INSTANCE, constantsCapacity);
		blizzOnlyConstants = new UnifiedMapWithHashingStrategy<>(
				CaseInsensitiveStringHashingStrategy.INSTANCE,
				blizzOnlyConstantsCapacity);
		blizzOnlyLayouts = new ArrayList<>(blizzOnlyLayoutsCapacity);
		handles = new UnifiedMap<>(handlesCapacity);
		templatesByFile = new UnifiedMapWithHashingStrategy<>(
				CaseInsensitiveStringHashingStrategy.INSTANCE,
				Math.max(0, templatesCapacity / 8));
		blizzOnlyTemplatesByFile = new UnifiedMapWithHashingStrategy<>(
				CaseInsensitiveStringHashingStrategy.INSTANCE,
				blizzOnlyTemplatesCapacity);
	}
	
	/**
	 * Returns a deep clone of this.
	 */
	@Override
	public Object deepCopy() {
		// clone with additional space for templates, constants, handles
		final UICatalogImpl clone = new UICatalogImpl(
				templates.size() + 550,
				blizzOnlyTemplates.size(),
				constants.size() + 150,
				blizzOnlyConstants.size(),
				blizzOnlyLayouts.size(),
				handles.size() + 300);
		// testing shows that iterators are not faster and are not thread safe
		int i;
		int len;
		for (i = 0, len = templates.size(); i < len; ++i) {
			final UITemplate templateCopy = (UITemplate) templates.get(i).deepCopy();
			clone.templates.add(templateCopy);
			indexTemplate(clone.templatesByFile, templateCopy);
		}
		for (i = 0, len = blizzOnlyTemplates.size(); i < len; ++i) {
			final UITemplate templateCopy = (UITemplate) blizzOnlyTemplates.get(i).deepCopy();
			clone.blizzOnlyTemplates.add(templateCopy);
			indexTemplate(clone.blizzOnlyTemplatesByFile, templateCopy);
		}
		for (final Map.Entry<String, UIConstant> entry : constants.entrySet()) {
			clone.constants.put(entry.getKey(), (UIConstant) entry.getValue().deepCopy());
		}
		for (final Map.Entry<String, UIConstant> entry : blizzOnlyConstants.entrySet()) {
			clone.blizzOnlyConstants.put(entry.getKey(), (UIConstant) entry.getValue().deepCopy());
		}
		clone.blizzOnlyLayouts.addAll(blizzOnlyLayouts);
		clone.handles.putAll(handles);
		
		clone.curBasePath = curBasePath;
		
		return clone;
	}
	
	private static void indexTemplate(final Map<String, List<UITemplate>> index, final UITemplate template) {
		index.computeIfAbsent(template.getFileName(), _ -> new ArrayList<>(1)).add(template);
	}
	
	@Override
	public void setParser(final ParsedXmlConsumer parser) {
		this.parser = parser;
	}
	
	@Override
	public void processDescIndex(final Path descIndexFile, final String raceId, final String consoleSkinId)
			throws SAXException, IOException, ParserConfigurationException, InterruptedException {
		
		final LayoutPathData layoutPathData = DescIndexReader.getLayoutPathList(descIndexFile);
		blizzOnlyLayouts.addAll(layoutPathData.notLoaded());
		
		final String descIndexPath = descIndexFile.toAbsolutePath().toString();
		final String basePath =
				descIndexPath.substring(0, descIndexPath.length() - descIndexFile.getFileName().toString().length());
		log.trace("descIndexPath={}\nbasePath={}", descIndexPath, basePath);
		
		processLayouts(layoutPathData.combined(), basePath, raceId, consoleSkinId);
		
		log.trace(
				"UICatalogSizes: templates={}, blizzTemplates={}, constants={}, blizzConstants={}, blizzLayouts={}, handles={}",
				templates.size(),
				blizzOnlyTemplates.size(),
				constants.size(),
				blizzOnlyConstants.size(),
				blizzOnlyLayouts.size(),
				handles.size());
	}
	
	/**
	 * @param toProcessList
	 * @param basePath
	 * @param raceId
	 * @param consoleSkinId
	 * @throws InterruptedException
	 * 		if the current thread was interrupted
	 */
	private void processLayouts(
			final List<String> toProcessList,
			final String basePath,
			final String raceId,
			final String consoleSkinId) throws InterruptedException {
		String basePathTemp;
		for (final String intPath : toProcessList) {
			final boolean isDevLayout = blizzOnlyLayouts.contains(intPath);
			log.trace("intPath={}\nisDevLayout={}", intPath, isDevLayout);
			basePathTemp = basePath;
			int lastIndex = 0;
			while (!new File(basePathTemp + File.separator + intPath).exists() && lastIndex != -1) {
				lastIndex = basePathTemp.lastIndexOf(File.separatorChar);
				if (lastIndex != -1) {
					basePathTemp = basePathTemp.substring(0, lastIndex);
					log.trace("basePathTemp={}", basePathTemp);
				} else {
					if (!isDevLayout) {
						log.error("ERROR: Cannot find layout file: {}", intPath);
					} else {
						log.warn("WARNING: Cannot find Blizz-only layout file: {}, so this is fine.", intPath);
					}
				}
			}
			if (lastIndex != -1) {
				curBasePath = basePathTemp;
				final Path layoutFilePath = Path.of(basePathTemp, intPath);
				try {
					processLayoutFile(layoutFilePath, raceId, isDevLayout, consoleSkinId, parser);
				} catch (final IOException e) {
					final String msg = String.format(
							"ERROR: encountered an Exception while processing the layout file '%s'.",
							layoutFilePath);
					log.error(msg, e);
				}
				if (Thread.interrupted()) {
					//noinspection NewExceptionWithoutArguments
					throw new InterruptedException();
				}
			}
		}
	}
	
	//	@Override
	private void processLayoutFile(
			final Path p,
			final String raceId,
			final boolean isDevLayout,
			final String consoleSkinId,
			final ParsedXmlConsumer parser) throws IOException {
		parser.parseFile(p, raceId, isDevLayout, consoleSkinId);
	}
	
	@Override
	public void processInclude(
			final String path,
			final boolean isDevLayout,
			final String raceId,
			final String consoleSkinId,
			final DeduplicationIntensity deduplicationAllowed) {
		log.trace("processing Include appearing within a real layout");
		
		String basePathTemp = getCurBasePath();
		while (!Files.exists(Path.of(basePathTemp, path))) {
			final int lastIndex = basePathTemp.lastIndexOf(File.separatorChar);
			if (lastIndex != -1) {
				basePathTemp = basePathTemp.substring(0, lastIndex);
				log.trace("basePathTemp={}", basePathTemp);
			} else {
				if (!isDevLayout) {
					log.error("ERROR: Cannot find layout file: {}", path);
				} else {
					log.warn("WARNING: Cannot find Blizz-only layout file: {}, so this is fine.", path);
				}
				return;
			}
		}
		final Path filePath = Path.of(basePathTemp, path);
		final XmlParser xmlParser = new XmlParserAalto();
		final UICatalogParser parserTemp = new UICatalogParser(this, xmlParser, deduplicationAllowed);
		try {
			parserTemp.parseFile(filePath, raceId, isDevLayout, consoleSkinId);
		} catch (final IOException e) {
			log.error("ERROR: while parsing include appearing within usual layouts.", e);
		}
		xmlParser.clear();
	}
	
	@Override
	public UITemplate[] getTemplatesOfPath(final String file) {
		final List<UITemplate> foundTemplates = getTemplatesByFileName(file);
		final List<UITemplate> foundBlizz = getBlizzOnlyTemplatesByFileName(file);
		if (!foundBlizz.isEmpty()) {
			log.error("ERROR: cannot modify Blizzard-only Template: {}", foundBlizz.getFirst().getFileName());
		}
		if (foundTemplates.isEmpty()) {
			log.warn("WARN: cannot find Layout file: {}", file);
		}
		return foundTemplates.toArray(new UITemplate[0]);
	}
	
	@Override
	public List<UITemplate> getTemplatesByFileName(final String fileName) {
		ensureTemplatesIndex();
		final List<UITemplate> list = templatesByFile.get(fileName);
		return list != null ? list : Collections.emptyList();
	}
	
	@Override
	public List<UITemplate> getBlizzOnlyTemplatesByFileName(final String fileName) {
		ensureTemplatesIndex();
		final List<UITemplate> list = blizzOnlyTemplatesByFile.get(fileName);
		return list != null ? list : Collections.emptyList();
	}
	
	private void ensureTemplatesIndex() {
		if (templatesByFile == null || blizzOnlyTemplatesByFile == null) {
			final Map<String, List<UITemplate>> newTemplatesByFile = new UnifiedMapWithHashingStrategy<>(
					CaseInsensitiveStringHashingStrategy.INSTANCE,
					Math.max(0, templates.size() / 8));
			for (final UITemplate template : templates) {
				indexTemplate(newTemplatesByFile, template);
			}
			final Map<String, List<UITemplate>> newBlizzTemplatesByFile = new UnifiedMapWithHashingStrategy<>(
					CaseInsensitiveStringHashingStrategy.INSTANCE,
					blizzOnlyTemplates.size());
			for (final UITemplate template : blizzOnlyTemplates) {
				indexTemplate(newBlizzTemplatesByFile, template);
			}
			templatesByFile = newTemplatesByFile;
			blizzOnlyTemplatesByFile = newBlizzTemplatesByFile;
		}
	}
	
	@Override
	public void postProcessParsing() {
		if (parser != null) {
			parser.deduplicate();
		}
	}
	
	/**
	 * @param fileName
	 * @param thisElem
	 * @param isDevLayout
	 * @return
	 * @throws UIException
	 */
	@Override
	public UITemplate addTemplate(final String fileName, final UIElement thisElem, final boolean isDevLayout)
			throws UIException {
		if (thisElem == null) {
			throw new UIException("Cannot create Template definition for a 'null' UIElement.");
		}
		
		final List<UITemplate> list = isDevLayout ? blizzOnlyTemplates : templates;
		final UITemplate template = new UITemplate(fileName, thisElem);
		list.add(template);
		if (isDevLayout) {
			if (blizzOnlyTemplatesByFile != null) {
				indexTemplate(blizzOnlyTemplatesByFile, template);
			}
		} else {
			if (templatesByFile != null) {
				indexTemplate(templatesByFile, template);
			}
		}
		return template;
	}
	
	/**
	 * Adds a Constant to the correct list. It removes other values and loggs warnings, if problems arise.
	 *
	 * @param constant
	 * @param isDevLayout
	 */
	@Override
	public void addConstant(final UIConstant constant, final boolean isDevLayout) {
		final String name = constant.getName();
		// register with parent/templates overriding previous constant values
		if (!isDevLayout) {
			// is general layout
			final boolean removedBlizzOnly = blizzOnlyConstants.remove(name) != null;
			constants.put(name, constant);
			if (removedBlizzOnly) {
				log.warn(
						"WARNING: constant '{}' overrides value from Blizz-only constant, so this might be fine.",
						name);
			}
		} else {
			// is blizz-only layout
			final boolean removedGeneral = constants.remove(name) != null;
			blizzOnlyConstants.put(name, constant);
			if (removedGeneral) {
				log.warn(
						"WARNING: constant '{}' from Blizz-only layout overrides a general constant, so this might be fine.",
						name);
			}
		}
	}
	
	@Override
	public @NonNull String getConstantValue(
			final String constantRef,
			final String raceId,
			final boolean isDevLayout,
			final String consoleSkinId) {
		int i = 0;
		final int len = constantRef.length();
		while (i < len && constantRef.charAt(i) == '#') {
			++i;
		}
		// no constant tag
		if (i == 0) {
			return constantRef;
		}
		final String constantName = constantRef.substring(i);
		if (log.isTraceEnabled()) {
			log.trace(
					"Encountered Constant: prefix='{}', constantName='{}'",
					constantRef.substring(0, i),
					constantName);
		}
		UIConstant c = constants.get(constantName);
		if (c != null) {
			return c.getValue();
		}
		// constant tag with race suffix
		if (i == 2) {
			c = constants.get(constantName + UNDERSCORE + raceId);
			if (c != null) {
				return c.getValue();
			}
		} else if (i == 3) {
			c = constants.get(constantName + UNDERSCORE + consoleSkinId);
			if (c != null) {
				return c.getValue();
			}
		} else if (i >= 4) {
			log.error(
					"ERROR: Encountered a constant definition with more than three #'{}' when its maximum is three '#'.",
					constantRef);
		}
		
		if (!isDevLayout) {
			log.warn(
					"WARNING: Did not find a constant definition for '{}', so '{}' is used instead.",
					constantRef,
					constantName);
		} else {
			// inside blizz-only
			c = blizzOnlyConstants.get(constantName);
			if (c != null) {
				return c.getValue();
			}
			log.warn(
					"WARNING: Did not find a constant definition for '{}', but it is a Blizz-only layout, so this is fine.",
					constantRef);
		}
		return constantName;
	}
	
	@Override
	public List<UITemplate> getTemplates() {
		return templates;
	}
	
	@Override
	public List<UITemplate> getBlizzOnlyTemplates() {
		return blizzOnlyTemplates;
	}
	
	@Override
	public Collection<UIConstant> getConstants() {
		return constants.values();
	}
	
	@Override
	public Collection<UIConstant> getBlizzOnlyConstants() {
		return blizzOnlyConstants.values();
	}
	
	@Override
	public Map<String, UIFrame> getHandles() {
		return handles;
	}
	
	@Override
	public List<String> getDevLayouts() {
		return blizzOnlyLayouts;
	}
	
	@Override
	public final boolean equals(final Object obj) {
		if (this == obj) {
			return true;
		}
		if (!(obj instanceof final UICatalogImpl uiCatalog)) {
			return false;
		}
		return Objects.equals(parser, uiCatalog.parser) && Objects.equals(templates, uiCatalog.templates) &&
				Objects.equals(blizzOnlyTemplates, uiCatalog.blizzOnlyTemplates) &&
				Objects.equals(constants, uiCatalog.constants) &&
				Objects.equals(blizzOnlyConstants, uiCatalog.blizzOnlyConstants) &&
				Objects.equals(blizzOnlyLayouts, uiCatalog.blizzOnlyLayouts) &&
				Objects.equals(handles, uiCatalog.handles) && Objects.equals(curBasePath, uiCatalog.curBasePath);
	}
	
	@Override
	public final int hashCode() {
		//noinspection ObjectInstantiationInEqualsHashCode
		return Objects.hash(
				parser,
				templates,
				blizzOnlyTemplates,
				constants,
				blizzOnlyConstants,
				blizzOnlyLayouts,
				handles,
				curBasePath);
	}
}
