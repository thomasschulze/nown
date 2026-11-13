# Nown release shrinking rules.
#
# Activities, services and the Accessibility service declared in the manifest,
# and resources referenced from XML, are kept automatically by AAPT-generated
# rules. Nown uses no reflection or serialization libraries, so no extra keep
# rules are needed today. Add rules here only together with the code that needs
# them, and explain why.

# Keep source file names and line numbers so crash stack traces from release
# builds can be retraced with the uploaded mapping.txt.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
