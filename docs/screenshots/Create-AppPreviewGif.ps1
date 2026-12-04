[CmdletBinding()]
param(
    [string]$ScreenshotsDirectory = $PSScriptRoot,
    [string]$OutputPath = (Join-Path $PSScriptRoot 'app-preview.gif')
)

$ErrorActionPreference = 'Stop'

$captures = @(
    Get-ChildItem -LiteralPath $ScreenshotsDirectory -Filter '*.png' -File |
        ForEach-Object {
            if ($_.BaseName -match '^(?<order>\d+)-') {
                [pscustomobject]@{
                    Order = [int]$Matches.order
                    File = $_
                }
            }
        } |
        Sort-Object Order
)

if ($captures.Count -lt 2) {
    throw "At least two numbered PNG captures are required in $ScreenshotsDirectory."
}

$duplicateOrders = @(
    $captures |
        Group-Object Order |
        Where-Object Count -gt 1
)
if ($duplicateOrders.Count -gt 0) {
    throw "Capture numbers must be unique: $($duplicateOrders.Name -join ', ')."
}

$java = $null
if ($env:JAVA_HOME) {
    $javaCandidate = Join-Path $env:JAVA_HOME 'bin\java.exe'
    if (Test-Path -LiteralPath $javaCandidate -PathType Leaf) {
        $java = $javaCandidate
    }
}
if (-not $java) {
    $javaCommand = Get-Command java.exe -ErrorAction SilentlyContinue
    if ($javaCommand) {
        $java = $javaCommand.Source
    }
}
if (-not $java) {
    $javaCandidates = @(
        (Join-Path $env:ProgramFiles 'Android\Android Studio\jbr\bin\java.exe'),
        (Join-Path $env:LOCALAPPDATA 'Programs\Android Studio\jbr\bin\java.exe')
    )
    $java = $javaCandidates |
        Where-Object { Test-Path -LiteralPath $_ -PathType Leaf } |
        Select-Object -First 1
}
if (-not $java) {
    throw 'Java was not found. Set JAVA_HOME or install a JDK (Android Studio JBR is supported).'
}

$javaSource = @'
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Iterator;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;

public class BuildAppPreviewGif {
    private static IIOMetadataNode getNode(IIOMetadataNode root, String name) {
        for (int i = 0; i < root.getLength(); i++) {
            if (name.equals(root.item(i).getNodeName())) {
                return (IIOMetadataNode) root.item(i);
            }
        }
        IIOMetadataNode node = new IIOMetadataNode(name);
        root.appendChild(node);
        return node;
    }

    private static BufferedImage normalize(File source) throws Exception {
        BufferedImage input = ImageIO.read(source);
        if (input == null) {
            throw new IllegalArgumentException("Not a readable image: " + source);
        }
        BufferedImage output = new BufferedImage(400, 898, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = output.createGraphics();
        graphics.setRenderingHint(
            RenderingHints.KEY_INTERPOLATION,
            RenderingHints.VALUE_INTERPOLATION_BICUBIC
        );
        graphics.drawImage(input, 0, 0, 400, 898, null);
        graphics.dispose();
        return output;
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 3) {
            throw new IllegalArgumentException("Expected output path and at least two captures");
        }
        Iterator<ImageWriter> writers = ImageIO.getImageWritersBySuffix("gif");
        if (!writers.hasNext()) {
            throw new IllegalStateException("No GIF writer is available");
        }

        ImageWriter writer = writers.next();
        try (ImageOutputStream stream = ImageIO.createImageOutputStream(new File(args[0]))) {
            writer.setOutput(stream);
            writer.prepareWriteSequence(null);
            for (int i = 1; i < args.length; i++) {
                BufferedImage image = normalize(new File(args[i]));
                ImageTypeSpecifier type = ImageTypeSpecifier.createFromRenderedImage(image);
                IIOMetadata metadata = writer.getDefaultImageMetadata(
                    type,
                    writer.getDefaultWriteParam()
                );
                String format = metadata.getNativeMetadataFormatName();
                IIOMetadataNode root = (IIOMetadataNode) metadata.getAsTree(format);
                IIOMetadataNode control = getNode(root, "GraphicControlExtension");
                control.setAttribute("disposalMethod", "none");
                control.setAttribute("userInputFlag", "FALSE");
                control.setAttribute("transparentColorFlag", "FALSE");
                control.setAttribute("delayTime", "100");
                control.setAttribute("transparentColorIndex", "0");

                if (i == 1) {
                    IIOMetadataNode extension = new IIOMetadataNode("ApplicationExtension");
                    extension.setAttribute("applicationID", "NETSCAPE");
                    extension.setAttribute("authenticationCode", "2.0");
                    extension.setUserObject(new byte[] {1, 0, 0});
                    getNode(root, "ApplicationExtensions").appendChild(extension);
                }

                metadata.setFromTree(format, root);
                writer.writeToSequence(new IIOImage(image, null, metadata), writer.getDefaultWriteParam());
            }
            writer.endWriteSequence();
        } finally {
            writer.dispose();
        }
    }
}
'@

$temporaryDirectory = Join-Path ([System.IO.Path]::GetTempPath()) "app-preview-$([Guid]::NewGuid().ToString('N'))"
New-Item -ItemType Directory -Path $temporaryDirectory | Out-Null
try {
    $javaFile = Join-Path $temporaryDirectory 'BuildAppPreviewGif.java'
    [System.IO.File]::WriteAllText(
        $javaFile,
        $javaSource,
        [System.Text.UTF8Encoding]::new($false)
    )
    $resolvedOutputPath = [System.IO.Path]::GetFullPath($OutputPath)
    $arguments = @($javaFile, $resolvedOutputPath) + @($captures.File.FullName)
    & $java @arguments
    if ($LASTEXITCODE -ne 0) {
        throw "GIF creation failed with exit code $LASTEXITCODE."
    }
}
finally {
    Remove-Item -LiteralPath $temporaryDirectory -Recurse -Force
}

Write-Host "Created $resolvedOutputPath from $($captures.Count) numbered captures (1 second each)."
